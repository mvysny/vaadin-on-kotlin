import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm") version "2.5.0"
    `maven-publish`
    signing
    id("io.github.gradle-nexus.publish-plugin") version "2.0.0"
}

defaultTasks("clean", "build")

allprojects {
    group = "eu.vaadinonkotlin"
    version = "0.19.1-SNAPSHOT"

    repositories {
        mavenCentral()
    }

    tasks.withType<KotlinCompile> {
        // Vaadin 25 requires JDK 21+ anyway
        compilerOptions.jvmTarget = JvmTarget.JVM_21
    }
}

subprojects {
    apply {
        plugin("maven-publish")
        plugin("kotlin")
        plugin("org.gradle.signing")
    }

    tasks.withType<Test> {
        useJUnitPlatform()
        testLogging {
            // to see the exception stacktraces of failed tests in the CI console.
            exceptionFormat = TestExceptionFormat.FULL
            showCauses = true
        }
    }

    java {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    // creates a reusable function which configures proper deployment to Maven Central
    ext["configureMavenCentral"] = { artifactId: String, description: String ->

        java {
            withJavadocJar()
            withSourcesJar()
        }

        tasks.withType<Javadoc> {
            isFailOnError = false
        }

        publishing {
            publications {
                create("mavenJava", MavenPublication::class.java).apply {
                    groupId = project.group.toString()
                    this.artifactId = artifactId
                    version = project.version.toString()
                    pom {
                        this.description = description
                        name = artifactId
                        url = "https://github.com/mvysny/vaadin-on-kotlin"
                        licenses {
                            license {
                                name = "The MIT License"
                                url = "https://opensource.org/licenses/MIT"
                                distribution = "repo"
                            }
                        }
                        developers {
                            developer {
                                id = "mavi"
                                name = "Martin Vysny"
                                email = "martin@vysny.me"
                            }
                        }
                        scm {
                            url = "https://github.com/mvysny/vaadin-on-kotlin"
                        }
                    }
                    from(components.findByName("java")!!)
                }
            }
        }

        signing {
            sign(publishing.publications["mavenJava"])
        }
    }
}

// The doc-layer tripwires; see design/verify_design_tripwires.sh and AGENTS.md, "Design docs".
// Needs bash and git, so it sits out the Windows leg of the CI matrix.
val verifyDesignTripwires = tasks.register<Exec>("verifyDesignTripwires") {
    description = "Checks the design docs: caps, cites, symlinks, the verbatim pitch."
    group = "verification"
    commandLine("./design/verify_design_tripwires.sh")
    onlyIf { !System.getProperty("os.name").startsWith("Windows") }
}
tasks.named("check") { dependsOn(verifyDesignTripwires) }

// v-herd.app's Gradle buildpack runs `./gradlew stage`, then the Procfile starts the script this
// installs. The buildpack only looks for a root-level `stage`; a subproject's would go unseen.
tasks.register("stage") {
    description = "Production build of vok-example-crud into its build/install/, for v-herd.app."
    group = "build"
    dependsOn(":vok-example-crud:installDist")
}

nexusPublishing {
    repositories {
        // see https://central.sonatype.org/publish/publish-portal-ossrh-staging-api/#configuration
        sonatype {
            nexusUrl.set(uri("https://ossrh-staging-api.central.sonatype.com/service/local/"))
            snapshotRepositoryUrl.set(uri("https://central.sonatype.com/repository/maven-snapshots/"))
        }
    }
}
