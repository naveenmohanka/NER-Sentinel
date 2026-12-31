FROM node:24-bookworm-slim AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
ARG NEXT_PUBLIC_API_BASE_URL
ARG NEXT_PUBLIC_OIDC_AUTHORITY
ARG NEXT_PUBLIC_OIDC_CLIENT_ID
ARG NEXT_PUBLIC_OIDC_SCOPE
ARG SENTINEL_REQUIRE_HOSTED_CONFIG=false
RUN node -e 'if(process.env.SENTINEL_REQUIRE_HOSTED_CONFIG==="true"){for(const k of ["NEXT_PUBLIC_API_BASE_URL","NEXT_PUBLIC_OIDC_AUTHORITY"]){const u=new URL(process.env[k]||"");if(u.protocol!=="https:" || u.username || u.password)throw Error(k+" must be HTTPS")}if(!process.env.NEXT_PUBLIC_OIDC_CLIENT_ID)throw Error("OIDC client ID required")}'
RUN npm run build

FROM node:24-bookworm-slim AS runtime
WORKDIR /app
ENV NODE_ENV=production
COPY --from=build --chown=node:node /app /app
USER node
EXPOSE 10000
CMD ["sh", "-c", "exec npm run start -- --hostname 0.0.0.0 --port ${PORT:-10000}"]
