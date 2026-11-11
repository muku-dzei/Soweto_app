# Standalone server build: no Android SDK is needed by the hosting provider.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /source
COPY gradlew ./
COPY gradle/wrapper/ gradle/wrapper/
COPY deployment/server-settings.gradle.kts settings.gradle.kts
COPY server/ server/
RUN chmod +x gradlew && ./gradlew --no-daemon :server:test :server:installDist

FROM eclipse-temurin:17-jre
WORKDIR /opt/market
COPY --from=build /source/server/build/install/server ./server
ENV MARKET_HOST=0.0.0.0 MARKET_PORT=10000 MARKET_DB=/data/marketplace.sqlite
RUN mkdir -p /data
EXPOSE 10000
VOLUME ["/data"]
ENTRYPOINT ["/opt/market/server/bin/server"]
