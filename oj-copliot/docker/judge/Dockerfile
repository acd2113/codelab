FROM eclipse-temurin:17-jdk-alpine

RUN apk add --no-cache \
    g++ \
    gcc \
    musl-dev \
    python3 \
    go \
    && adduser -D -s /bin/sh judge

# 判题包装脚本（超时+内存采集）
COPY wrapper.sh /usr/local/bin/judge-wrapper
RUN chmod +x /usr/local/bin/judge-wrapper

# 创建判题工作目录
RUN mkdir -p /judge && chown judge:judge /judge

WORKDIR /judge
USER judge
