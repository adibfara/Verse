import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    val uiTestComposeDesktop = compose.desktop.currentOs
    jvm {
        val mainCompilation = compilations.getByName("main")
        compilations.create("uiTest") {
            associateWith(mainCompilation)
            defaultSourceSet {
                dependencies {
                    implementation(libs.kotlin.test)
                    implementation(libs.kotlin.testJunit)
                    implementation(libs.kotlinx.coroutinesTest)
                    implementation(libs.compose.uiTest)
                    implementation(uiTestComposeDesktop)
                }
            }
        }
    }

    android {
        namespace = "com.github.adibfara.verse.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        androidResources.enable = true

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        withHostTest {
        }
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }

    sourceSets {
        val jvmSharedMain by creating {
            dependsOn(commonMain.get())
        }
        jvmMain.get().dependsOn(jvmSharedMain)
        androidMain.get().dependsOn(jvmSharedMain)

        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
        }
        jvmMain.dependencies {
            implementation(libs.pdfbox)
            implementation(libs.mp3spi)
            implementation(libs.vorbisspi)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.kotlinx.coroutinesCore)
            implementation(libs.kotlinx.serializationJson)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.composeViewmodel)
            implementation(libs.jetbrains.markdown)
            implementation(libs.haze)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutinesTest)
        }
        jvmTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutinesTest)
        }
    }
}

val jvmUiTestCompilation = kotlin.jvm().compilations.getByName("uiTest")

tasks.register<Test>("uiTest") {
    group = "verification"
    description = "Runs headless Desktop and Mobile UI screenshot scenarios."
    testClassesDirs = jvmUiTestCompilation.output.classesDirs
    classpath = jvmUiTestCompilation.output.allOutputs + jvmUiTestCompilation.runtimeDependencyFiles
    systemProperty("verse.uiCapturesDir", layout.buildDirectory.dir("ui-captures").get().asFile.absolutePath)
    systemProperty("java.awt.headless", "true")
    outputs.upToDateWhen { false }
}

compose.resources {
    packageOfResClass = "com.github.adibfara.verse.resources"
}
