FROM eclipse-temurin:17-jre-alpine
RUN apk add --no-cache curl docker su-exec && adduser -D app
WORKDIR /app
RUN mkdir -p logs uploads && chown app:app logs uploads
COPY backend/codelab.jar app.jar
COPY oj-copliot/docker-entrypoint.sh /docker-entrypoint.sh
RUN chmod +x /docker-entrypoint.sh
EXPOSE 8080
VOLUME /app/logs
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 CMD curl -f http://localhost:8080/actuator/health || exit 1
ENV JAVA_OPTS=""
ENTRYPOINT ["/docker-entrypoint.sh"]
