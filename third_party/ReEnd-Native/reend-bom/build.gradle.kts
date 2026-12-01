plugins {
    `java-platform`
    `maven-publish`
}

group = "com.selios.reend"
version = "0.1.0"

dependencies {
    constraints {
        api("com.selios.reend:reend-foundation:0.1.0")
        api("com.selios.reend:reend-platform:0.1.0")
        api("com.selios.reend:reend-components:0.1.0")
        api("com.selios.reend:reend-patterns:0.1.0")
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["javaPlatform"])
            artifactId = "reend-bom"
        }
    }
}
