FROM golang:1.22-alpine AS builder
WORKDIR /src
COPY go.mod ./
COPY . .
RUN go mod tidy && CGO_ENABLED=0 GOOS=linux go build -trimpath -ldflags="-s -w" -o /out/signaling .

FROM alpine:3.20
RUN apk add --no-cache ca-certificates wget
RUN adduser -D -H -u 10001 appuser
USER appuser
COPY --from=builder /out/signaling /usr/local/bin/signaling
EXPOSE 8443
ENTRYPOINT ["/usr/local/bin/signaling"]
