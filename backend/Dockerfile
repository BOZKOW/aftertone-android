FROM node:22-alpine
WORKDIR /app
COPY --chown=node:node src ./src
USER node
ENV NODE_ENV=production PORT=8788
CMD ["node", "src/origin.mjs"]
