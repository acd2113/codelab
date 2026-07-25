#!/bin/sh
# CodeLab Judge Wrapper
# 用法: wrapper.sh <timeout_sec> <output_mem_file> -- <command...>
# 在指定超时内运行命令，同时监控子进程内存峰值(HWM)，写入 mem_peak 文件。
# 退出码: 0=正常退出, 124=超时被kill, 1xx=被信号终止(1xx)
TIMEOUT=$1
OUTFILE=$2
shift 2
# 去掉分隔符 --
shift

# 启动目标命令
"$@" &
PID=$!
PEAK=0

# 超时杀手
(sleep "$TIMEOUT" && kill -KILL $PID 2>/dev/null) &
KILLER=$!

# 轮询 VmHWM（驻留内存峰值，单位 kB）
while kill -0 $PID 2>/dev/null; do
  HWM=$(awk '/VmHWM/{print $2}' /proc/$PID/status 2>/dev/null)
  if [ -n "$HWM" ] && [ "$HWM" -gt "$PEAK" ]; then
    PEAK=$HWM
  fi
  sleep 0.05
done

kill $KILLER 2>/dev/null
wait $KILLER 2>/dev/null

# 写入内存峰值
echo "$PEAK" > "$OUTFILE"

# 返回子进程退出码
wait $PID 2>/dev/null
exit $?
