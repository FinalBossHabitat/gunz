plugins { java }
repositories { mavenCentral(); maven("https://repo.papermc.io/repository/maven-public/") }
dependencies { compileOnly("io.papermc.paper:paper-api:26.4.1.build.94-beta") }
java.toolchain.languageVersion.set(JavaLanguageVersion.of(25))
tasks.jar { archiveFileName.set("Gunz.jar") }
tasks.register<JavaExec>("rulesTest") {
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("kr.gunz.RulesTest")
    dependsOn(tasks.testClasses)
}
tasks.check { dependsOn("rulesTest") }
