plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktor)
    application
    alias(libs.plugins.kotlinSerialization)
}

group = "io.jadu.emojicannon"
version = "1.0.0"
application {
    mainClass.set("io.jadu.emojicannon.ApplicationKt")
    
    val isDevelopment: Boolean = project.ext.has("development")
    applicationDefaultJvmArgs = listOf("-Dio.ktor.development=$isDevelopment")
}

// Build the Wasm student web-app and copy it into the server's static resources
// so that one `./gradlew :server:run` serves everything on port 8080.
val deployWeb by tasks.registering(Copy::class) {
    dependsOn(":composeApp:wasmJsBrowserDistribution")
    from(project(":composeApp").layout.buildDirectory.dir("dist/wasmJs/productionExecutable"))
    into(layout.projectDirectory.dir("src/main/resources/web"))
}

tasks.named("processResources") {
    dependsOn(deployWeb)
}

dependencies {
    implementation(projects.shared)
    implementation(libs.logback)
    implementation(libs.ktor.serverCore)
    implementation(libs.ktor.serverNetty)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.kotlin.testJunit)
    implementation(libs.ktor.server.websockets)
    implementation(libs.ktor.server.cors)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
}