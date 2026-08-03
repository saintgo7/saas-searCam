package com.searcam

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import dagger.hilt.android.testing.HiltTestApplication

/**
 * 계측 테스트용 JUnit 러너.
 *
 * 실제 [SearCamApp] 대신 [HiltTestApplication] 을 띄운다. 테스트에서
 * `@HiltAndroidTest` 가 만든 컴포넌트를 주입받으려면 애플리케이션이
 * Hilt 테스트용이어야 하기 때문이다.
 *
 * `build.gradle.kts` 의 `testInstrumentationRunner` 가 이 클래스를 가리킨다.
 */
class HiltTestRunner : AndroidJUnitRunner() {

    override fun newApplication(
        cl: ClassLoader?,
        className: String?,
        context: Context?,
    ): Application = super.newApplication(cl, HiltTestApplication::class.java.name, context)
}
