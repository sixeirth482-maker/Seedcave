pluginManagement {
	repositories {
		maven { name = "Fabric"; url = uri("https://maven.fabricmc.net/") }
		mavenCentral()
		gradlePluginPortal()
	}
	plugins {
		id("net.fabricmc.fabric-loom-remap") version "1.14-SNAPSHOT"
	}
}
rootProject.name = "seed-cave-overlay"
