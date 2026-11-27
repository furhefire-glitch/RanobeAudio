plugins { `kotlin-dsl` }

repositories { mavenCentral() }

dependencies { implementation("org.json:json:20240303") }

sourceSets.main { kotlin.srcDir("../app/src/main/java/com/ranobe/audioreader/tts/bin") }
