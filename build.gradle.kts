import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.gradle.api.attributes.Bundling
import org.gradle.api.attributes.Category
import org.gradle.api.attributes.LibraryElements
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmVersion
import java.net.URI

plugins {
    id("java")
    id("io.github.goooler.shadow") version "8.1.8"
    id("maven-publish")
}

group = "de.varilx"
version = project.property("project_version") as String

val paperVersion = project.property("paper_version") as String
val paperModernVersion = project.property("paper_modern_version") as String
val targetJava = 21
val modernJava = 25

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://reposilite.veylor.net/Varilx")
}

val modernApiCompileClasspath: Configuration by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, Usage.JAVA_API))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category::class.java, Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements::class.java, LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling::class.java, Bundling.EXTERNAL))
        attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, modernJava)
    }
}

val crossCompatTestRuntimeOnly: Configuration by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    // PaperMC API (universal jar compiles against 1.21.11 / Java 21, runs on 1.21.x through 26.4.x)
    compileOnly("io.papermc.paper:paper-api:$paperVersion")

    // Lombok & JetBrains Annotations (compile-only, not shaded into plugin jar)
    compileOnly("org.projectlombok:lombok:1.18.48")
    annotationProcessor("org.projectlombok:lombok:1.18.48")
    compileOnly("org.jetbrains:annotations:26.0.2")

    // Base API
    implementation("de.varilx:base-api:1.3.3")

    // Unit tests
    testImplementation("io.papermc.paper:paper-api:$paperVersion")
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    // Adventure 5 runtime (Paper 26.x) for cross-compatibility proof
    crossCompatTestRuntimeOnly(platform("net.kyori:adventure-bom:5.2.0"))
    crossCompatTestRuntimeOnly("net.kyori:adventure-api")
    crossCompatTestRuntimeOnly("net.kyori:adventure-text-minimessage")
    crossCompatTestRuntimeOnly("net.kyori:adventure-text-serializer-plain")

    // Forward-API compile proof against Paper 26.4.x + Java 25 (never shipped)
    modernApiCompileClasspath("io.papermc.paper:paper-api:$paperModernVersion")
    modernApiCompileClasspath("org.projectlombok:lombok:1.18.48")
    modernApiCompileClasspath("org.jetbrains:annotations:26.0.2")
    modernApiCompileClasspath("de.varilx:base-api:1.3.3")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(targetJava))
}

tasks.withType<JavaCompile>().matching { it.name != "modernApiCompile" }.configureEach {
    options.encoding = "UTF-8"
    options.release.set(targetJava)
}

tasks.register<JavaCompile>("modernApiCompile") {
    description = "Compiles sources against Paper $paperModernVersion (Java $modernJava) to verify forward API compatibility."
    group = "verification"
    source = sourceSets.main.get().allJava
    classpath = modernApiCompileClasspath
    options.annotationProcessorPath = configurations.annotationProcessor.get()
    destinationDirectory.set(layout.buildDirectory.dir("modernApiCompile/classes"))
    javaCompiler.set(javaToolchains.compilerFor {
        languageVersion.set(JavaLanguageVersion.of(modernJava))
    })
    options.encoding = "UTF-8"
    options.release.set(modernJava)
    options.compilerArgs.add("-Xlint:removal")
}

tasks.test {
    useJUnitPlatform()
}

tasks.register<Test>("crossCompatTest") {
    description = "Runs unit tests compiled against Adventure 4 on an Adventure 5 (Paper 26.x) runtime."
    group = "verification"
    useJUnitPlatform()
    testClassesDirs = sourceSets.test.get().output.classesDirs
    val withoutAdventure = sourceSets.test.get().runtimeClasspath.filter { file ->
        !file.name.lowercase().contains("adventure")
    }
    classpath = sourceSets.test.get().output + withoutAdventure + crossCompatTestRuntimeOnly
}

tasks.processResources {
    val props = mapOf("version" to version)
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand(props)
    }
}

tasks.named<ShadowJar>("shadowJar") {
    archiveClassifier.set("")
    exclude("com/mongodb/**")
    exclude("org/hibernate/**")
    exclude("org/sqlite/**")
    exclude("org/glassfish/**")
    exclude("org/bson/**")
    exclude("net/bytebuddy/**")
    exclude("jakarta/**")
}

tasks.register<Jar>("sourcesJar") {
    archiveClassifier.set("sources")
    from(sourceSets.main.get().allJava)
}

tasks.named("check") {
    dependsOn("modernApiCompile")
    dependsOn("crossCompatTest")
}

publishing {
    repositories {
        maven {
            name = "Reposilite"
            url = URI("https://reposilite.veylor.net/Varilx")
            credentials {
                username = System.getenv("REPOSILITE_USER") ?: "Dario"
                password = System.getenv("REPOSILITE_TOKEN")
            }
        }
    }
    publications {
        register<MavenPublication>("gpr") {
            groupId = "$group"
            version = version
            artifact(tasks.named<ShadowJar>("shadowJar").get())
            artifact(tasks.named<Jar>("sourcesJar").get())
        }
    }
}

tasks.named("publishGprPublicationToReposiliteRepository") {
    dependsOn(tasks.named("jar"))
}
