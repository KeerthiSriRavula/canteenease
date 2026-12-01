# =============================================================================
# Stage 1: Build WAR with Maven + Java 17
# =============================================================================
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /app

# Cache Maven dependencies first
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy source and build canteenease.war
COPY src ./src
RUN mvn clean package -DskipTests

# =============================================================================
# Stage 2: Run on Apache Tomcat 10.1 (Serves app at root URL "/")
# =============================================================================
FROM tomcat:10.1-jdk17

# Remove default Tomcat sample webapps
RUN rm -rf /usr/local/tomcat/webapps/*

# Deploy as ROOT.war so the live URL is https://your-domain/ instead of /canteenease/
COPY --from=builder /app/target/canteenease.war /usr/local/tomcat/webapps/ROOT.war

EXPOSE 8080

# Render/Railway/Koyeb pass a dynamic $PORT env var; update Tomcat's HTTP Connector port before launch
CMD ["sh", "-c", "sed -i \"s/port=\\\"8080\\\"/port=\\\"${PORT:-8080}\\\"/\" /usr/local/tomcat/conf/server.xml && exec catalina.sh run"]
