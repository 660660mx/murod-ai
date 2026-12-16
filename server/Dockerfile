FROM gradle:8.14.3-jdk17 AS build
WORKDIR /src
COPY core/src/main/kotlin/uz/m1/core/net core/src/main/kotlin/uz/m1/core/net
COPY server server
RUN cd server && gradle --no-daemon installDist

FROM eclipse-temurin:17-jre
COPY --from=build /src/server/build/install/m1-server /app
USER nobody
CMD ["/app/bin/m1-server"]
