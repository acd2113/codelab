import { ref } from 'vue'
import { Client } from '@stomp/stompjs'

const connected = ref(false)
let client = null
let pendingSubs = []
let retryCount = 0
const MAX_RETRIES = 10

export function useWebSocket() {
  function connect() {
    if (client && client.connected) return

    const wsUrl = `${location.protocol === 'https:' ? 'wss:' : 'ws:'}//${location.host}/ws`

    client = new Client({
      brokerURL: wsUrl,
      debug: () => {},
      reconnectDelay: 5000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      maxWebSocketChunkSize: 8192,
    })

    client.onConnect = () => {
      retryCount = 0
      connected.value = true
      // 处理排队中的订阅
      const subs = [...pendingSubs]
      pendingSubs = []
      subs.forEach(({ dest, callback }) => {
        client.subscribe(dest, callback)
      })
    }

    client.onWebSocketError = () => {
      retryCount++
      if (retryCount >= MAX_RETRIES) {
        client.deactivate()
        client = null
      }
    }
    client.onDisconnect = () => {
      connected.value = false
    }

    client.onStompError = () => {
      connected.value = false
      retryCount++
      if (retryCount >= MAX_RETRIES) {
        client.deactivate()
        client = null
      }
    }

    client.activate()
  }

  function disconnect() {
    if (client) {
      client.deactivate()
      client = null
    }
    retryCount = 0
    pendingSubs = []
    connected.value = false
  }

  function subscribe(dest, callback) {
    if (client && client.connected) {
      return client.subscribe(dest, (msg) => {
        try {
          callback(JSON.parse(msg.body))
        } catch (e) { /* */ }
      })
    }
    // 连接未建立 → 排队等待
    pendingSubs.push({ dest, callback })
    return {
      unsubscribe: () => {
        pendingSubs = pendingSubs.filter(s => s.dest !== dest)
        // 如果是已订阅的，尝试取消
        if (client && client.connected) {
          try { client.unsubscribe(dest) } catch (e) { /* */ }
        }
      }
    }
  }

  function subscribeJudgeResult(userId, callback) {
    return subscribe('/user/queue/judge-result', callback)
  }

  function subscribeNotification(userId, callback) {
    return subscribe('/user/queue/notification', callback)
  }

  function subscribeContestRanking(contestId, callback) {
    return subscribe(`/topic/contest/${contestId}/ranking`, callback)
  }

  return {
    connected,
    connect,
    disconnect,
    subscribeJudgeResult,
    subscribeNotification,
    subscribeContestRanking,
  }
}
