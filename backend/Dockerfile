FROM node:22-alpine
WORKDIR /app
COPY --chown=node:node src ./src
USER node
ENV NODE_ENV=production PORT=8788
HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 CMD ["node", "src/health.mjs"]
CMD ["node", "src/origin.mjs"]
