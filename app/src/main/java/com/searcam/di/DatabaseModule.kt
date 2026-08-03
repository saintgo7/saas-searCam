package com.searcam.di

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.room.Room
import com.searcam.data.local.AppDatabase
import com.searcam.data.local.dao.ChecklistDao
import com.searcam.data.local.dao.DeviceDao
import com.searcam.data.local.dao.ReportDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.sqlcipher.database.SupportFactory
import timber.log.Timber
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Singleton

/**
 * Room 데이터베이스 DI 모듈
 *
 * AppDatabase 싱글톤 인스턴스와 각 DAO를 제공한다.
 * DAO는 DB 인스턴스에서 직접 파생되므로 별도 싱글톤 선언 불필요.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    /**
     * Room AppDatabase 싱글톤 — SQLCipher 암호화 적용
     *
     * Android Keystore에서 AES-256 키를 생성/조회하여 DB 암호화 패스프레이즈로 사용한다.
     * 루팅 기기 또는 adb 백업으로도 평문 데이터 접근이 불가능하다.
     */
    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        val passphrase = getDatabasePassphrase(context)
        val factory = SupportFactory(passphrase)
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "searcam.db"
        )
            .openHelperFactory(factory)
            .addMigrations(AppDatabase.MIGRATION_1_2)
            // 등록된 마이그레이션이 없는 경로에서만 재생성으로 떨어진다.
            // v1→v2 는 위 마이그레이션이 처리하므로 저장된 리포트가 유지된다.
            .fallbackToDestructiveMigration()
            .build()
    }

    private const val KEY_ALIAS = "searcam_db_key"
    private const val PREFS_NAME = "searcam_db_secret"
    private const val PREF_PASSPHRASE = "passphrase_ct"
    private const val PREF_IV = "passphrase_iv"
    private const val PASSPHRASE_BYTES = 32
    private const val GCM_TAG_BITS = 128
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    /**
     * SQLCipher 패스프레이즈를 얻는다.
     *
     * **Keystore 키를 패스프레이즈로 직접 쓸 수 없다.** AndroidKeyStore에 들어간
     * 키는 TEE/StrongBox 밖으로 나오지 않도록 설계돼 있어 `SecretKey.encoded` 가
     * **항상 null** 이다. 예전 구현이 그 값을 그대로 반환하는 바람에 앱이 DB를
     * 만드는 첫 순간 NPE로 죽었다(계측 스모크 테스트가 이 크래시를 잡았다).
     *
     * 그래서 표준 방식인 **키 래핑**을 쓴다.
     *   1. 최초 실행 시 [SecureRandom] 으로 32바이트 패스프레이즈를 만든다.
     *   2. Keystore의 AES-256/GCM 키로 그 패스프레이즈를 암호화해서
     *      암호문과 IV만 SharedPreferences에 남긴다.
     *   3. 이후 실행에서는 암호문을 Keystore 키로 복호화해 패스프레이즈를 복원한다.
     *
     * 평문 패스프레이즈는 저장되지 않고, 복호화에 필요한 키는 기기 밖으로 나갈 수
     * 없다. 따라서 adb 백업이나 루팅으로 파일을 통째로 가져가도 DB를 열 수 없다.
     */
    private fun getDatabasePassphrase(context: Context): ByteArray {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val secretKey = getOrCreateKeystoreKey()

        val storedCt = prefs.getString(PREF_PASSPHRASE, null)
        val storedIv = prefs.getString(PREF_IV, null)

        if (storedCt != null && storedIv != null) {
            return runCatching {
                Cipher.getInstance(TRANSFORMATION).run {
                    init(
                        Cipher.DECRYPT_MODE,
                        secretKey,
                        GCMParameterSpec(GCM_TAG_BITS, Base64.decode(storedIv, Base64.NO_WRAP)),
                    )
                    doFinal(Base64.decode(storedCt, Base64.NO_WRAP))
                }
            }.getOrElse { e ->
                // 복호화 실패는 Keystore 키가 사라졌다는 뜻이다(기기 초기화, 잠금화면
                // 해제 등). 기존 DB는 어차피 열 수 없으므로 새 패스프레이즈로 재출발한다.
                Timber.w(e, "저장된 DB 패스프레이즈를 복호화하지 못함 — 새로 생성한다")
                newPassphrase(prefs, secretKey)
            }
        }

        Timber.d("DB 패스프레이즈 신규 생성")
        return newPassphrase(prefs, secretKey)
    }

    /** 새 패스프레이즈를 만들어 Keystore 키로 봉인한 뒤 반환한다. */
    private fun newPassphrase(
        prefs: android.content.SharedPreferences,
        secretKey: SecretKey,
    ): ByteArray {
        val passphrase = ByteArray(PASSPHRASE_BYTES).also { SecureRandom().nextBytes(it) }

        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, secretKey)
        }
        val ciphertext = cipher.doFinal(passphrase)

        prefs.edit()
            .putString(PREF_PASSPHRASE, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            .putString(PREF_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .commit() // DB를 열기 전에 반드시 기록돼야 한다 — apply()의 비동기 저장은 위험하다

        return passphrase
    }

    /** Keystore의 래핑 키를 가져오고, 없으면 만든다. 이 키는 기기 밖으로 나가지 않는다. */
    private fun getOrCreateKeystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

        if (keyStore.containsAlias(KEY_ALIAS)) {
            val entry = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
            if (entry != null) return entry.secretKey
            Timber.w("Keystore 항목이 손상됨 — 키를 재생성한다")
            keyStore.deleteEntry(KEY_ALIAS)
        }

        Timber.d("DB 래핑 키 신규 생성")
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generateKey()
        }
    }

    /**
     * 스캔 리포트 DAO
     */
    @Provides
    fun provideReportDao(database: AppDatabase): ReportDao = database.reportDao()

    /**
     * 탐지된 네트워크 기기 DAO
     */
    @Provides
    fun provideDeviceDao(database: AppDatabase): DeviceDao = database.deviceDao()

    /**
     * 체크리스트 DAO
     */
    @Provides
    fun provideChecklistDao(database: AppDatabase): ChecklistDao = database.checklistDao()
}
