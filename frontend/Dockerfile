FROM node:18-alpine

WORKDIR /app
COPY . .
RUN npm ci
RUN npm run build
RUN rm -rf src/ static/
CMD ["node","build/index.js"]