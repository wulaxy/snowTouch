#!/usr/bin/env bash
# 一键跑全部自测(tools/*Test.java):全源码编译 + 逐个运行 + 汇总。
# 网络类自测用本地 mock 服务器,不联网;只有首次下 OkHttp 依赖 jar
# 需要网络(版本与 build.gradle 保持一致,改那边记得改这里)。
# Windows 原生环境用 tools/run_selftests.ps1(同一套逻辑,不依赖符号链接)。
set -uo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"

# --- JDK ---
if [ -x "$ROOT/../toolchain/jdk/bin/java" ]; then
  JAVA_HOME="$ROOT/../toolchain/jdk"
elif [ -z "${JAVA_HOME:-}" ]; then
  echo "找不到 JDK:先跑 ./build.sh 备工具链,或设 JAVA_HOME" >&2
  exit 1
fi
export JAVA_HOME
JAVAC="$JAVA_HOME/bin/javac"
JAVA="$JAVA_HOME/bin/java"

# --- android.jar(全源码编译要用;自测本身不跑安卓代码) ---
ANDROID_JAR="$ROOT/../toolchain/platform-35/android-35/android.jar"
if [ ! -f "$ANDROID_JAR" ]; then
  echo "找不到 android.jar:先跑 ./build.sh 备工具链" >&2
  exit 1
fi

# --- OkHttp 依赖 jar(网络类源码编译/运行要用) ---
DEPS="$ROOT/.cache/deps"
mkdir -p "$DEPS"
fetch_jar() { # 文件名 URL
  if [ ! -s "$DEPS/$1" ]; then
    echo "下载 $1"
    curl -sS -L -o "$DEPS/$1" "$2" || { echo "下载失败 $1" >&2; exit 1; }
  fi
}
fetch_jar okhttp-4.12.0.jar \
  https://repo1.maven.org/maven2/com/squareup/okhttp3/okhttp/4.12.0/okhttp-4.12.0.jar
fetch_jar okio-jvm-3.6.0.jar \
  https://repo1.maven.org/maven2/com/squareup/okio/okio-jvm/3.6.0/okio-jvm-3.6.0.jar
fetch_jar kotlin-stdlib-1.8.21.jar \
  https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/1.8.21/kotlin-stdlib-1.8.21.jar
CP="$ANDROID_JAR:$DEPS/okhttp-4.12.0.jar:$DEPS/okio-jvm-3.6.0.jar:$DEPS/kotlin-stdlib-1.8.21.jar"

# --- 编译:全部 src + 全部自测 ---
OUT="$ROOT/build/selftest/classes"
rm -rf "$ROOT/build/selftest"
mkdir -p "$OUT"
find src tools -name '*.java' > "$ROOT/build/selftest/sources.txt"
echo "编译 $(wc -l < "$ROOT/build/selftest/sources.txt") 个 Java 文件..."
if ! "$JAVAC" -encoding UTF-8 -cp "$CP" -d "$OUT" \
      @"$ROOT/build/selftest/sources.txt"; then
  echo "编译失败" >&2
  exit 1
fi

# IPv6 优先的环境里 Java 连 127.0.0.1 会被路由到外网接口,
# 本地 mock 服务器连不上;强制 IPv4 栈(普通环境无害)。
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Djava.net.preferIPv4Stack=true -Dfile.encoding=UTF-8"

# --- 逐个运行 ---
pass=0
fail=0
failed=""
for f in tools/*Test.java; do
  name="$(basename "$f" .java)"
  case "$name" in
    PinyinSelfTest)    args="assets/pinyin.txt assets/chars.txt assets/bigram.txt" ;;
    PinyinCorpusTest)  args="assets/pinyin.txt assets/bigram.txt assets/trigram.txt" ;;
    PinyinEvalTest)    args="assets/pinyin.txt tools/eval/pinyin_eval.tsv tools/eval/pinyin_eval_daily.tsv tools/eval/pinyin_eval_assoc.tsv" ;;
    PinyinNegativeSelfTest) args="assets/pinyin.txt" ;;
    DictQualitySelfTest) args="assets/pinyin.txt" ;;
    V12SelfTest)       args="assets/opencc.txt" ;;
    VoiceCorrectSelfTest) args="assets/pinyin.txt" ;;
    VoiceShortSelfTest)  args="assets/pinyin.txt" ;;
    DictCatsSelfTest)   args="assets/pinyin.txt assets/dict-cats.txt" ;;
    KeyNeighborSelfTest) args="assets/pinyin.txt" ;;
    *)                 args="" ;;
  esac
  echo "=== $name ==="
  # shellcheck disable=SC2086
  if timeout 300 "$JAVA" -cp "$OUT:$CP" "$name" $args; then
    pass=$((pass + 1))
  else
    fail=$((fail + 1))
    failed="$failed $name"
    echo "*** $name 失败 ***"
  fi
done

echo
echo "自测汇总:通过 $pass,失败 $fail${failed:+ (失败:$failed)}"
[ "$fail" -eq 0 ]
