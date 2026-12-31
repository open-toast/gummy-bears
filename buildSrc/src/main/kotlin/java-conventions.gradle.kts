repositories {
    // Prototype: versioned type descriptors are not in a released version of Expediter yet. The snapshot is published
    // from the Expediter worktree with
    // ./gradlew :core:publishMainPublicationToMavenLocal :model:publishMainPublicationToMavenLocal \
    //     :proto:publishMainPublicationToMavenLocal -Dmaven.repo.local=$PWD/build/prototype-repo --no-configuration-cache
    maven {
        url = uri(rootProject.layout.projectDirectory.dir("../expediter-requires-api/build/prototype-repo"))

        content {
            includeGroup("com.toasttab.expediter")
        }
    }

    mavenCentral()
    mavenLocal()
    google()
}

plugins {
    `java-library`
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks {
    jar {
        isPreserveFileTimestamps = false
    }
}
