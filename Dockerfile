# ---------- Stage 1: build the jar ----------
FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /build

# Download dependencies first; this layer is cached as long as pom.xml does not change
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN ./mvnw dependency:go-offline -q

COPY src src
RUN ./mvnw package -DskipTests -q

# ---------- Stage 2: run the app ----------
FROM eclipse-temurin:25-jre-noble

# Semgrep is a Python tool; install it in its own virtual environment
RUN apt-get update \
    && apt-get install -y --no-install-recommends python3 python3-venv \
    && rm -rf /var/lib/apt/lists/* \
    && python3 -m venv /opt/semgrep \
    && /opt/semgrep/bin/pip install --no-cache-dir semgrep==1.187.0
ENV PATH="/opt/semgrep/bin:${PATH}"

# Run as an unprivileged user, not root
RUN useradd --create-home --shell /usr/sbin/nologin app

WORKDIR /app
COPY --from=build /build/target/*.jar app.jar
COPY semgrep/rules.yml semgrep/rules.yml
USER app

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]