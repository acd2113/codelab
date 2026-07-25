#!/bin/sh
set -e

# 动态匹配宿主 docker 组 GID（docker.sock 挂载后 GID 由宿主决定）
if [ -S /var/run/docker.sock ]; then
    DOCKER_GID=$(stat -c '%g' /var/run/docker.sock 2>/dev/null || echo "")
    if [ -n "$DOCKER_GID" ] && [ "$DOCKER_GID" != "0" ]; then
        # 查是否有组已经占用这个 GID（如 ping 组占 999）
        EXISTING_GROUP=$(getent group "$DOCKER_GID" | cut -d: -f1)
        if [ -n "$EXISTING_GROUP" ]; then
            addgroup app "$EXISTING_GROUP" 2>/dev/null || true
            echo "docker.sock GID=$DOCKER_GID, app 已加入 $EXISTING_GROUP 组"
        else
            addgroup -g "$DOCKER_GID" docker 2>/dev/null || true
            addgroup app docker 2>/dev/null || true
            echo "docker.sock GID=$DOCKER_GID, app 已加入 docker 组"
        fi
    fi
fi

# 切到 app 用户启动 Java
exec su-exec app java $JAVA_OPTS -jar app.jar
