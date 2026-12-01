# frontend(Next.js 화면 서버) 이미지. 빌드도 컨테이너 안에서 한다.
# - 실행은 root가 아닌 node 사용자로 한다(TKIK001-D009 위험 완화).

FROM node:24-slim AS build
WORKDIR /work
ENV NEXT_TELEMETRY_DISABLED=1
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
# rewrites의 Spring Boot 주소는 빌드 때 정해진다(next.config.ts).
ARG BACKEND_URL=http://backend:8080
ENV BACKEND_URL=${BACKEND_URL}
RUN npm run build

FROM node:24-slim
WORKDIR /app
ENV NODE_ENV=production \
    NEXT_TELEMETRY_DISABLED=1 \
    HOSTNAME=0.0.0.0 \
    PORT=3000
COPY --from=build --chown=node:node /work/.next/standalone ./
COPY --from=build --chown=node:node /work/.next/static ./.next/static
COPY --from=build --chown=node:node /work/public ./public
USER node
EXPOSE 3000
CMD ["node", "server.js"]
