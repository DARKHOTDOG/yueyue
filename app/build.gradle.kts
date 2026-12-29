plugins {
    alias(libs.plugins.android.application)
}

android {
    // 应用的唯一身份标识，也是代码所在的文件夹路径
    namespace = "com.yueyue.calendar"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.yueyue.calendar"
        // 最低支持安卓 8.0，这样可以直接使用系统自带的日期工具
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "1.1"
    }

    // 正式包的签名：签名文件在工程的 keystore 文件夹里，密码写在 gradle.properties 中
    signingConfigs {
        create("release") {
            storeFile = file("../keystore/yueyue-release.jks")
            storePassword = (project.findProperty("YUEYUE_STORE_PASSWORD") as String?)
            keyAlias = "yueyue"
            keyPassword = (project.findProperty("YUEYUE_KEY_PASSWORD") as String?)
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            // 注意：这里不开启代码压缩优化。实测开启后 App 一打开就崩溃，
            // 不开启时安装包约 0.9MB，仍然很小。
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// 这个 App 只用安卓系统自带的功能，不需要引入任何额外的库，安装包因此更小
