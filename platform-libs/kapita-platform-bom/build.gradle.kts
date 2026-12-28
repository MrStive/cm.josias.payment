plugins {
    `java-platform`
    `maven-publish`
}

javaPlatform {
    allowDependencies()
}

dependencies {
    api(platform("org.springframework.boot:spring-boot-dependencies:4.1.0"))

    constraints {
        api(project(":kapita-domain-entity-core"))
        api(project(":kapita-kafka-inbound-autoconfigure"))
        api(project(":kapita-kafka-inbound-starter"))
        api(project(":kapita-security-jwt-autoconfigure"))
        api(project(":kapita-security-jwt-starter"))
        api(project(":kapita-jpa-eclipselink-autoconfigure"))
        api(project(":kapita-jpa-eclipselink-starter"))
    }
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["javaPlatform"])
            artifactId = "kapita-platform-bom"
        }
    }
}
