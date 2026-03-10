# Build stage
FROM eclipse-temurin:21-jdk AS builder
WORKDIR /app
RUN curl -L "https://github.com/sbt/sbt/releases/download/v1.10.6/sbt-1.10.6.tgz" | tar xz -C /usr/local
ENV PATH="/usr/local/sbt/bin:$PATH"
COPY build.sbt .
COPY project/ project/
RUN sbt update
COPY src/ src/
RUN sbt assembly

# Runtime stage
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
WORKDIR /app
COPY --from=builder /app/target/scala-3.3.4/eval-bench-assembly-0.1.0.jar app.jar
USER appuser
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
    CMD wget -qO- http://localhost:8080/health || exit 1
CMD ["java", "-jar", "app.jar"]
