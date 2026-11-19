FROM node:20-alpine AS build
WORKDIR /app
COPY resqlink-frontend/package*.json ./
RUN npm ci
COPY resqlink-frontend/ ./
RUN npm run build

FROM nginx:1.27-alpine
COPY docker/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/resqlink-frontend/browser /usr/share/nginx/html
EXPOSE 80
