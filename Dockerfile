# ==========================================================
# 单域名整站部署：前端 dist 打包进 jar 的 static 目录，
# 部署后一个域名同时提供页面与 /api 接口，无需跨域配置。
# ==========================================================

# 阶段一：构建 Vue 前端
FROM node:20-alpine AS frontend
WORKDIR /fe
# 先只拷依赖清单，利用 Docker 层缓存
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --registry=https://registry.npmmirror.com
COPY frontend/ ./
RUN npm run build

# 阶段二：构建后端可执行 jar
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q -DskipTests dependency:go-offline
COPY src ./src
# 用前端阶段产物替换静态目录，清掉仓库里残留的旧 hash 文件
RUN rm -rf ./src/main/resources/static && mkdir -p ./src/main/resources/static
COPY --from=frontend /fe/dist ./src/main/resources/static
RUN mvn -B -q -DskipTests package

# 阶段三：运行，只保留 JRE 与 jar
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
ENV TZ=Asia/Shanghai
ENV LANG=C.UTF-8
COPY --from=build /build/target/speakmate-1.0.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java -XX:MaxRAMPercentage=70 -Dfile.encoding=UTF-8 -Duser.timezone=Asia/Shanghai -jar app.jar"]
