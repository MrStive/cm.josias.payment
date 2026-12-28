plugins {
    `java-library`
    `maven-publish`
}

dependencies {
    api(platform("org.springframework.boot:spring-boot-dependencies:4.1.0"))
    api("jakarta.persistence:jakarta.persistence-api:3.2.0")
    compileOnly("org.eclipse.persistence:org.eclipse.persistence.jpa:5.0.2")
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "kapita-domain-entity-core"
        }
    }
}
