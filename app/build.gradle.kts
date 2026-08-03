plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.kapt)
    alias(libs.plugins.hilt)
}

// 리포트 업로드 공유 토큰 — gradle.properties·-P 또는 SEARCAM_REPORT_TOKEN 환경변수로 주입한다.
// 값 자체는 저장소에 커밋하지 않는다. 미주입 시 빈 값이며 서버가 401로 거부한다.
val reportApiToken: String = providers.gradleProperty("searcam.reportToken")
    .orElse(providers.environmentVariable("SEARCAM_REPORT_TOKEN"))
    .getOrElse("")

android {
    namespace = "com.searcam"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.searcam"
        minSdk = 26          // Android 8.0 (Oreo) 이상
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField("String", "REPORT_API_TOKEN", "\"$reportApiToken\"")

        // Hilt 계측 테스트는 HiltTestApplication 을 띄우는 러너가 필요하다.
        testInstrumentationRunner = "com.searcam.HiltTestRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isDebuggable = true
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        // Compose 컴파일러 버전은 Kotlin 1.9.22에 맞춰 설정
        kotlinCompilerExtensionVersion = "1.5.8"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    // Room 스키마 내보내기 경로
    kapt {
        arguments {
            arg("room.schemaLocation", "$projectDir/schemas")
        }
    }
}

dependencies {
    // AndroidX Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    // Jetpack Compose (BOM으로 버전 통합 관리)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    // Navigation
    implementation(libs.navigation.compose)

    // Lifecycle
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)

    // Hilt (DI)
    implementation(libs.hilt.android)
    kapt(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Room (로컬 DB)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    kapt(libs.room.compiler)

    // CameraX
    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.camerax.extensions)

    // Coroutines
    implementation(libs.coroutines.core)
    implementation(libs.coroutines.android)

    // 로깅 (Timber: 릴리즈 빌드에서 자동 비활성화)
    implementation(libs.timber)

    // HTTP (스캔 보고서 업로드)
    implementation(libs.okhttp)

    // DB 암호화 (SQLCipher — 스캔 이력 평문 저장 방지)
    implementation(libs.sqlcipher)

    // 차트 (자기장 그래프)
    implementation(libs.mpandroidchart)

    // ── 단위 테스트 ──
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.coroutines.test)
    // ScanReportJson 이 org.json 을 쓰는데 android.jar 쪽은 전부 스텁이라
    // 단위 테스트에서는 실제 구현을 넣어 줘야 한다.
    testImplementation(libs.json)

    // ── Android 계측 테스트 ──
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
    // 화면들이 hiltViewModel() 을 기본 인자로 쓰므로 계측 테스트에도 Hilt 그래프가 필요하다.
    androidTestImplementation(libs.hilt.android.testing)
    kaptAndroidTest(libs.hilt.compiler)
}

// Hilt: kapt 오류를 더 명확하게 출력
kapt {
    correctErrorTypes = true
}
