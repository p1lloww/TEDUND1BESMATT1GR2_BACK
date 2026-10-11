# Back-end image for the delivery mode of docker-compose.yml (GES-09, D23, RNF019).
# Stage 1 compiles with the JDK; stage 2 only runs the jar, with the JRE and without the source code.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/
# The tests run in the PR pipeline (they need the database and Mailpit); here only the jar is built.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q -DskipTests package

FROM eclipse-temurin:21-jre
# Dedicated user: the application never runs as root.
RUN useradd --system --no-create-home --shell /usr/sbin/nologin scea
WORKDIR /app
COPY --from=build /build/target/scea-*.jar app.jar
USER scea
# Reached only by the proxy, on the "app" network: docker-compose.yml publishes no port for it.
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
