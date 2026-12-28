plugins {
    `java-library`
    `maven-publish`
}

dependencies {
    api(platform("org.springframework.boot:spring-boot-dependencies:4.1.0"))
    api(project(":kapita-domain-entity-core"))
    api(project(":kapita-jpa-eclipselink-autoconfigure"))
    api("org.springframework.boot:spring-boot-starter-data-jpa") {
        exclude(group = "org.springframework.boot", module = "spring-boot-hibernate")
        exclude(group = "org.hibernate.orm", module = "hibernate-core")
    }
    api("org.eclipse.persistence:org.eclipse.persistence.jpa:5.0.2")
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "kapita-jpa-eclipselink-starter"
        }
    }
}
