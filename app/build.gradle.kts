import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.parser.Parser
import org.commonmark.renderer.html.HtmlRenderer

buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        classpath("org.commonmark:commonmark-ext-gfm-tables:0.24.0")
    }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "ru.glockapps.whereismymoney"
    compileSdk = 37

    defaultConfig {
        applicationId = "ru.glockapps.whereismymoney"
        minSdk = 34
        //noinspection OldTargetApi
        targetSdk = 35
        versionCode = 1
        versionName = "1.2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    androidResources{
        generateLocaleConfig = true
    }
    testOptions {
        // Robolectric needs merged resources (string ids used by ViewModels)
        unitTests.isIncludeAndroidResources = true
    }
}

abstract class RenderDocumentation : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val englishGuide: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val russianGuide: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val readme: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val russianReadme: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val notices: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun render() {
        val extensions = listOf(TablesExtension.create())
        val parser = Parser.builder().extensions(extensions).build()
        val renderer = HtmlRenderer.builder()
            .extensions(extensions)
            .escapeHtml(true)
            .sanitizeUrls(true)
            .build()

        fun html(markdown: String) = renderer.render(parser.parse(markdown))

        val directory = outputDirectory.dir("documentation").get().asFile
        directory.mkdirs()
        directory.resolve("help-en.html").writeText(html(englishGuide.get().asFile.readText()))
        directory.resolve("help-ru.html").writeText(html(russianGuide.get().asFile.readText()))

        val thirdPartyNotices = html(notices.get().asFile.readText())
        fun renderCredits(source: RegularFileProperty, asset: String) {
            val introduction = source.get().asFile.readText()
                .replace("](THIRD_PARTY_NOTICES.md)", "](#third-party-notices)")
            directory.resolve(asset).writeText(
                html(introduction) + "<hr><section id=\"third-party-notices\" lang=\"en\">" +
                    thirdPartyNotices + "</section>",
            )
        }

        renderCredits(readme, "credits.html")
        renderCredits(russianReadme, "credits-ru.html")
    }
}

val renderDocumentation = tasks.register<RenderDocumentation>("renderDocumentation") {
    val repository = rootProject.layout.projectDirectory
    englishGuide.set(repository.file("USERGUIDE.md"))
    russianGuide.set(repository.file("USERGUIDE.ru.md"))
    readme.set(repository.file("README.md"))
    russianReadme.set(repository.file("README.ru.md"))
    notices.set(repository.file("THIRD_PARTY_NOTICES.md"))
    outputDirectory.set(layout.buildDirectory.dir("generated/documentationAssets"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(renderDocumentation, RenderDocumentation::outputDirectory)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Built-in Kotlin (AGP 9): jvmTarget defaults to compileOptions.targetCompatibility
kotlin {
    compilerOptions {
        freeCompilerArgs.add("-opt-in=kotlin.RequiresOptIn")
    }
}

dependencies {
    // Android
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
    implementation(libs.androidx.appcompat)
    implementation(libs.compose.colorpicker)
    implementation(libs.compose.charts)

    // Navigation
    implementation(libs.androidx.navigation)
    implementation(libs.kotlin.serialization)

    // Dependency injection
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    // Database
    implementation(libs.androidx.room.ktx)
    implementation(libs.room.backup)
    ksp(libs.androidx.room.compiler)

    // REST API client
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)

    // Other
    implementation(libs.accompanist.permissions)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
}
