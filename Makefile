.PHONY: build test format check-format

build:
	./gradlew build

test:
	./gradlew -PgameTests runGameTestServer

format:
	./gradlew spotlessApply

check-format:
	./gradlew spotlessCheck
