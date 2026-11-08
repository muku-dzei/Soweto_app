plugins {
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

application {
    mainClass = "com.soweto.server.ServerMain"
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

dependencies {
    implementation("com.google.code.gson:gson:2.11.0") {
        // Gson annotations are compile-only metadata; no runtime classes use them.
        exclude(group = "com.google.errorprone", module = "error_prone_annotations")
    }
    implementation("org.xerial:sqlite-jdbc:3.41.2.2")
    testImplementation("junit:junit:4.13.2")
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 17
}

tasks.test {
    useJUnit()
    maxParallelForks = 1
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}
