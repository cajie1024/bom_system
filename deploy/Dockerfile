FROM node:24.14.0-bookworm-slim AS frontend-build
WORKDIR /workspace
COPY scripts/pnpmw scripts/pnpmw
COPY frontend/package.json frontend/pnpm-lock.yaml frontend/
RUN ./scripts/pnpmw --dir frontend install --frozen-lockfile
COPY api api
COPY frontend frontend
RUN ./scripts/pnpmw --dir frontend api:check \
    && ./scripts/pnpmw --dir frontend contract:verify \
    && ./scripts/pnpmw --dir frontend build

FROM eclipse-temurin:25-jdk-noble AS application-build
WORKDIR /workspace
COPY backend backend
COPY --from=frontend-build /workspace/frontend/dist frontend/dist
RUN cd backend && ./mvnw -Ppackage-spa clean verify

FROM eclipse-temurin:25-jre-noble AS runtime
ARG VCS_REF=unknown
LABEL org.opencontainers.image.title="RingFlow" \
      org.opencontainers.image.revision="${VCS_REF}" \
      org.opencontainers.image.source="https://github.com/cajie1024/bom_system"
RUN groupadd --system ringflow \
    && useradd --system --gid ringflow --home-dir /nonexistent --shell /usr/sbin/nologin ringflow
WORKDIR /opt/ringflow
COPY --from=application-build --chown=ringflow:ringflow /workspace/backend/ringflow-app/target/ringflow-app-0.1.0-SNAPSHOT.jar app.jar
USER ringflow
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -Dfile.encoding=UTF-8"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
