# Reverse proxy image (GES-09, D23, RNF013): Nginx carrying the Angular build.
# The front-end lives in another repository, so it comes in as the named build context "front"
# (additional_contexts in docker-compose.yml, FRONT_DIR in .env). Only the paths copied below are read.

FROM node:22-alpine AS front-build
WORKDIR /front
COPY --from=front package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY --from=front angular.json tsconfig.json tsconfig.app.json ./
COPY --from=front public/ public/
COPY --from=front src/ src/
RUN npx ng build --configuration production

FROM nginx:1.29-alpine
# openssl creates the local certificate on the first start (10-generate-certificate.sh).
RUN apk add --no-cache openssl
COPY 10-generate-certificate.sh /docker-entrypoint.d/
# Rendered by the image into /etc/nginx/conf.d/default.conf, replacing ${PUBLIC_HTTPS_PORT}.
COPY default.conf.template /etc/nginx/templates/
COPY --from=front-build /front/dist/scea-front/browser/ /usr/share/nginx/html/
EXPOSE 80 443
