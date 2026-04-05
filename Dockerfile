# ═══════════════════════════════════════════════════════════════════
#  Multi-Stage Docker Build — Ad Events Service
#
#  WHY MULTI-STAGE?
#    Stage 1 (build): Full JDK + Gradle → compiles the app (~800MB)
#    Stage 2 (runtime): Slim JRE only → runs the app (~200MB)
#    Result: 75% smaller image = faster pulls, faster pod startup in K8s
#
#  WHY eclipse-temurin (not openjdk)?
#    Temurin is the community successor to AdoptOpenJDK. It's the most
#    widely used production JDK distribution with LTS support.
# ═══════════════════════════════════════════════════════════════════

# ── Stage 1: Build ──────────────────────────────────────────────
FROM eclipse-temurin:17-jdk AS build

WORKDIR /app

# Copy Gradle files first (for Docker layer caching)
# If dependencies don't change, this layer is cached → faster rebuilds
COPY build.gradle settings.gradle ./
COPY gradle/ gradle/

# Copy source code
COPY src/ src/

# Build the fat JAR (skip tests for Docker build — tests run in CI)
RUN apt-get update && apt-get install -y wget unzip && \
    wget -q https://services.gradle.org/distributions/gradle-8.6-bin.zip && \
    unzip -q gradle-8.6-bin.zip && \
    ./gradle-8.6/bin/gradle bootJar --no-daemon

# ── Stage 2: Runtime ───────────────────────────────────────────
FROM eclipse-temurin:17-jre

WORKDIR /app

# Copy the built JAR from the build stage
COPY --from=build /app/build/libs/*.jar app.jar

# ── JVM Tuning for Containers ──
# -XX:+UseG1GC          → G1 garbage collector (low-pause, good for containers)
# -XX:MaxRAMPercentage   → Use 75% of container memory for heap (not a fixed -Xmx)
#                          This lets K8s resource limits control memory, not hardcoded values
# -XX:+UseStringDeduplication → Reduces memory for repeated strings (publisher IDs, ad unit IDs)
ENV JAVA_OPTS="-XX:+UseG1GC -XX:MaxRAMPercentage=75.0 -XX:+UseStringDeduplication"

# Expose the service port
EXPOSE 8080

# Health check — K8s has its own, but this is for Docker standalone
HEALTHCHECK --interval=30s --timeout=3s --retries=3 \
    CMD wget -q --spider http://localhost:8080/api/v1/events/health || exit 1

# Run the application
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
