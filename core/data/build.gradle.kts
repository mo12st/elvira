plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.paperink.core.data"
    compileSdk = 34
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(project(":core:model"))
    implementation("androidx.core:core-ktx:1.13.1")
    api("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    // OCR for scanned PDFs: the TessBaseAPI wrapper plus the native Tesseract and Leptonica.
    implementation("com.github.adaptech-cz.Tesseract4Android:tesseract4android:4.8.0")
    // Real text and inline images out of a born-digital PDF: Android's PdfRenderer has no text.
    // Measured cost in this app is 8.4 MB of APK, not the 4 MB I first estimated, so it stays out
    // until the reflow view that uses it is built and its real size is put to him.
    // implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    // Translation that runs on the phone: the text never leaves the device.
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.mlkit:language-id:17.0.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    testImplementation("junit:junit:4.13.2")
    // A real org.json on the JVM: the parser tests run the same code Android runs.
    testImplementation("org.json:json:20240303")
    testImplementation("org.robolectric:robolectric:4.12.2")
    testImplementation("androidx.test:core:1.5.0")
    testImplementation("androidx.work:work-testing:2.9.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}
