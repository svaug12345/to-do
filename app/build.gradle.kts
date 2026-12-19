plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")   // l'interface est écrite en Jetpack Compose
}

android {
    namespace = "com.svaug.todo"
    compileSdk = 36   // Android 16

    defaultConfig {
        applicationId = "com.svaug.todo"
        minSdk = 26          // Android 8 minimum
        targetSdk = 36
        // ⚠️ À augmenter à CHAQUE mise à jour (versionCode +1, versionName au choix) :
        // c'est en comparant versionName au dernier numéro publié sur GitHub que l'appli détecte une nouveauté.
        versionCode = 1 // test
        versionName = "0.9.0"
    }

    // Clé de signature fixe : indispensable pour installer une mise à jour
    // par-dessus l'ancienne version sans désinstaller (et donc sans perdre les tâches).
    signingConfigs {
        create("release") {
            storeFile = file("todo.jks")
            storePassword = "todo-sv"
            keyAlias = "todo"
            keyPassword = "todo-sv"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        buildConfig = true   // donne accès au numéro de version dans le code (BuildConfig.VERSION_NAME)
        compose = true
    }

    // Les avertissements de "lint" ne doivent pas bloquer la compilation sur GitHub
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        // Quelques briques de Compose sont encore marquées "expérimentales" (glisser pour supprimer…)
        freeCompilerArgs += "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    // La "BOM" fixe des versions compatibles entre elles pour toutes les briques Compose
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    // Glance : le widget, décrit avec la même logique que les écrans Compose
    implementation("androidx.glance:glance-appwidget:1.1.1")
    // WorkManager : la synchronisation, qui attend le réseau s'il n'y en a pas et continue appli fermée
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Tests automatiques, lancés par le robot avant chaque publication
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")   // sur un PC, la version Android de JSON n'existe pas
}
