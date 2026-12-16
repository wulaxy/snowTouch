#!/usr/bin/env bash
# snowTouch 一键构建:备工具链/生成资产(缺什么下什么,已存在就跳过),
# 最后调 Gradle(./gradlew assembleDebug)出包。
# 产物 dist/snowTouch-<versionName>.apk;加 --no-dist 只出
# build/outputs/apk/debug/snowTouch-debug.apk,不复制到 dist。
set -euo pipefail
cd "$(dirname "$0")"
ROOT="$PWD"
TC="$ROOT/../toolchain"
# IPv6 优先的环境里 Java 连 127.0.0.1 会被路由到外网接口,
# Gradle 守护进程握手直接失败(云端实测);强制 IPv4 栈,普通环境无害。
export JAVA_TOOL_OPTIONS="-Djava.net.preferIPv4Stack=true -Dfile.encoding=UTF-8"

# --- JDK ---
if [ ! -x "$TC/jdk/bin/java" ]; then
  mkdir -p "$TC"
  curl -sS -L -o "$TC/jdk.tar.gz" \
    "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"
  mkdir -p "$TC/jdk" && tar xzf "$TC/jdk.tar.gz" -C "$TC/jdk" --strip-components=1
  rm "$TC/jdk.tar.gz"
fi
export JAVA_HOME="$TC/jdk"
export PATH="$JAVA_HOME/bin:$PATH"

# --- Android platform + build-tools(直下官方 zip,不走 sdkmanager) ---
mkdir -p "$TC/dl"
if [ ! -f "$TC/platform-35/android-35/android.jar" ]; then
  [ -s "$TC/dl/platform-35_r02.zip" ] || curl -sS -L -o "$TC/dl/platform-35_r02.zip" \
    https://dl.google.com/android/repository/platform-35_r02.zip
  mkdir -p "$TC/platform-35" && unzip -q -o "$TC/dl/platform-35_r02.zip" -d "$TC/platform-35"
fi
if [ ! -x "$TC/build-tools-35/android-15/aapt2" ]; then
  [ -s "$TC/dl/build-tools_r35_linux.zip" ] || curl -sS -L -o "$TC/dl/build-tools_r35_linux.zip" \
    https://dl.google.com/android/repository/build-tools_r35_linux.zip
  mkdir -p "$TC/build-tools-35" && unzip -q -o "$TC/dl/build-tools_r35_linux.zip" -d "$TC/build-tools-35"
fi
ANDROID_JAR="$TC/platform-35/android-35/android.jar"
BT="$TC/build-tools-35/android-15"

# --- Android SDK 目录(给 Gradle/AGP 用) ---
# 工具链里是散装的 platform-35/build-tools-35,AGP 要标准 SDK 布局:
# 在 ../toolchain/android-sdk 下软链拼出来,不重复下载。
SDK="$TC/android-sdk"
mkdir -p "$SDK/platforms" "$SDK/build-tools" "$SDK/licenses"
[ -e "$SDK/platforms/android-35" ] || \
  ln -s "$TC/platform-35/android-35" "$SDK/platforms/android-35"
[ -e "$SDK/build-tools/35.0.0" ] || \
  ln -s "$TC/build-tools-35/android-15" "$SDK/build-tools/35.0.0"
# SDK 许可证哈希(AGP 检查用,标准值)
if [ ! -f "$SDK/licenses/android-sdk-license" ]; then
  printf '\n8933bad161af4178b1185d1a37fbf41ea5269c55\nd56f5187479451eabf01fb78af6dfcb131a6481e\n24333f8a63b6825ea9c5514f83c2829b004d1fee\n' \
    > "$SDK/licenses/android-sdk-license"
fi
export ANDROID_HOME="$SDK"
export ANDROID_SDK_ROOT="$SDK"
# local.properties 让直接跑 ./gradlew 也能找到 SDK(本机路径,不进仓库)
printf 'sdk.dir=%s\n' "$SDK" > local.properties

# --- sherpa-onnx 原生库(arm64) ---
if [ ! -f libs/arm64-v8a/libsherpa-onnx-jni.so ]; then
  mkdir -p .cache libs/arm64-v8a
  [ -s .cache/sherpa.tar.bz2 ] || curl -sS -L -o .cache/sherpa.tar.bz2 \
    https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-v2.0.4-android.tar.bz2
  tar --no-same-owner -xjf .cache/sherpa.tar.bz2 -C .cache ./jniLibs/arm64-v8a
  # 只拷真正加载的两个:代码只 loadLibrary("sherpa-onnx-jni"),
  # 它只依赖 onnxruntime;c-api/cxx-api 没人用,不拷不进包。
  cp .cache/jniLibs/arm64-v8a/libsherpa-onnx-jni.so \
     .cache/jniLibs/arm64-v8a/libonnxruntime.so libs/arm64-v8a/
fi
# 旧构建拷进来的死重顺手清掉(build.gradle 也已 excludes 双保险)
rm -f libs/arm64-v8a/libsherpa-onnx-c-api.so \
      libs/arm64-v8a/libsherpa-onnx-cxx-api.so

# --- 简繁词典资产(OpenCC,先于拼音词典:gen_dict 繁体过滤要读它) ---
if [ ! -s assets/opencc.txt ]; then
  mkdir -p .cache/opencc assets
  for f in STCharacters STPhrases TSCharacters TSPhrases; do
    [ -s ".cache/opencc/$f.txt" ] || curl -sS -L -o ".cache/opencc/$f.txt" \
      "https://raw.githubusercontent.com/BYVoid/OpenCC/master/data/dictionary/$f.txt"
  done
  python3 tools/gen_opencc.py
fi

# --- 拼音词典资产(含单字全表 chars.txt) ---
if [ ! -s assets/pinyin.txt ] || [ ! -s assets/chars.txt ] || [ ! -s assets/dict-cats.txt ]; then
  mkdir -p .cache assets
  [ -s .cache/pinyin.txt ] || curl -sS -L -o .cache/pinyin.txt \
    https://raw.githubusercontent.com/mozillazg/pinyin-data/master/pinyin.txt
  [ -s .cache/jieba-dict.txt ] || curl -sS -L -o .cache/jieba-dict.txt \
    https://raw.githubusercontent.com/fxsjy/jieba/master/jieba/dict.txt
  # CC-CEDICT(CC BY-SA 4.0)词级读音校验:防单字读音笛卡尔积
  # 造出没有(meiwei)这类假读音;只在生成期用,不进包
  if [ ! -s .cache/cedict.txt ]; then
    curl -sS -L -o .cache/cedict.zip \
      https://www.mdbg.net/chinese/export/cedict/cedict_1_0_ts_utf-8_mdbg.zip
    python3 -c "import zipfile;z=zipfile.ZipFile('.cache/cedict.zip');open('.cache/cedict.txt','wb').write(z.read(z.namelist()[0]))"
  fi
  # 通用规范汉字表8105字顺序表(国家字表,一级3500/二级3000/三级1605)
  [ -s .cache/tongyong8105.txt ] || curl -sS -L -o .cache/tongyong8105.txt \
    "https://raw.githubusercontent.com/iDvel/The-Table-of-General-Standard-Chinese-Characters/master/1-8105%E7%BA%AF%E6%B1%89%E5%AD%97%EF%BC%88%E6%8C%89%E9%A1%BA%E5%BA%8F%E6%8E%92%E5%88%97%EF%BC%89.txt"
  # 开源词频:essay-simp(LGPL-3.0)主排序 + 字幕口语词频(CC BY-SA 4.0)
  # 校准 + THUOCL 全分类(MIT)补词;缺了 gen_dict 会降级并警告
  [ -s .cache/essay-simp/essay-zh-hans.txt ] || git clone --depth 1 \
    https://github.com/rime/rime-essay-simp.git .cache/essay-simp
  [ -s .cache/thuocl/data/THUOCL_IT.txt ] || git clone --depth 1 \
    https://github.com/thunlp/THUOCL.git .cache/thuocl
  if [ ! -s .cache/freqwords/content/2016/zh/zh_50k.txt ]; then
    git clone --depth 1 --filter=blob:none --sparse \
      https://github.com/hermitdave/FrequencyWords.git .cache/freqwords
    (cd .cache/freqwords && git sparse-checkout set content/2016/zh)
  fi
  python3 tools/gen_dict.py
fi

# --- 二元搭配表+字级三元 LM(LCCC-base 对话语料 MIT,离线统计) ---
if [ ! -s assets/bigram.txt ] || [ ! -s assets/trigram.txt ]; then
  mkdir -p .cache/lccc assets
  [ -s .cache/lccc/lccc_base_train.jsonl.gz ] || curl -sS -L \
    -o .cache/lccc/lccc_base_train.jsonl.gz \
    "https://huggingface.co/datasets/silver/lccc/resolve/main/lccc_base_train.jsonl.gz"
  [ -s assets/bigram.txt ] || python3 tools/gen_bigram.py
  [ -s assets/trigram.txt ] || python3 tools/gen_trigram.py
fi

# --- Gradle 环境:代理与自签 CA(Java 不读 http_proxy/SSL_CERT_FILE) ---
GRADLE_ARGS=()
PROXY_URL="${https_proxy:-${HTTPS_PROXY:-${http_proxy:-${HTTP_PROXY:-}}}}"
if [ -n "$PROXY_URL" ]; then
  # 代理参数只进进程参数,不写进工程文件
  mkdir -p .cache
  PROXY_URL="$PROXY_URL" python3 - > .cache/gradle-proxy-args.txt <<'PYEOF'
import os
from urllib.parse import urlparse, unquote
u = urlparse(os.environ["PROXY_URL"])
for scheme in ("http", "https"):
    print(f"-DsystemProp.{scheme}.proxyHost={u.hostname}")
    print(f"-DsystemProp.{scheme}.proxyPort={u.port}")
    if u.username:
        print(f"-DsystemProp.{scheme}.proxyUser={unquote(u.username)}")
    if u.password:
        print(f"-DsystemProp.{scheme}.proxyPassword={unquote(u.password)}")
print("-DsystemProp.http.nonProxyHosts=localhost|127.0.0.1")
print("-DsystemProp.https.nonProxyHosts=localhost|127.0.0.1")
# 最后一行给 GRADLE_OPTS(Wrapper 下载与客户端 JVM 用)
opts = []
for scheme in ("http", "https"):
    opts.append(f"-D{scheme}.proxyHost={u.hostname}")
    opts.append(f"-D{scheme}.proxyPort={u.port}")
    if u.username:
        opts.append(f"-D{scheme}.proxyUser={unquote(u.username)}")
    if u.password:
        opts.append(f"-D{scheme}.proxyPassword={unquote(u.password)}")
print("GRADLE_OPTS=" + " ".join(opts))
PYEOF
  chmod 600 .cache/gradle-proxy-args.txt
  while IFS= read -r line; do
    case "$line" in
      GRADLE_OPTS=*) export GRADLE_OPTS="${GRADLE_OPTS:-} ${line#GRADLE_OPTS=}" ;;
      *) GRADLE_ARGS+=("$line") ;;
    esac
  done < .cache/gradle-proxy-args.txt
fi
if [ -n "${SSL_CERT_FILE:-}" ] && [ -f "$SSL_CERT_FILE" ]; then
  # 系统 CA 包里有 JDK 不信任的自签 CA(如代理 MITM)时,
  # 把多出来的证书导入一份 cacerts 副本给 Gradle 用。
  TS="$ROOT/.cache/gradle-truststore.jks"
  if [ ! -f "$TS" ] || [ "$SSL_CERT_FILE" -nt "$TS" ]; then
    mkdir -p .cache/ca-split
    rm -f .cache/ca-split/*.pem
    cp "$JAVA_HOME/lib/security/cacerts" "$TS"
    known="$(keytool -list -v -keystore "$TS" -storepass changeit 2>/dev/null \
      | grep -i 'SHA256:' | tr -d ' :' | tr 'A-F' 'a-f' | sort -u)"
    awk '/BEGIN CERTIFICATE/{n++} {print > (".cache/ca-split/cert" n ".pem")}' \
      "$SSL_CERT_FILE"
    for cert in .cache/ca-split/*.pem; do
      fp="$(openssl x509 -in "$cert" -noout -fingerprint -sha256 2>/dev/null \
        | cut -d= -f2 | tr -d ':' | tr 'A-F' 'a-f')"
      if [ -n "$fp" ] && ! printf '%s\n' "$known" | grep -qx "sha256$fp"; then
        keytool -importcert -noprompt -storetype JKS -keystore "$TS" \
          -storepass changeit -alias "extra-$fp" -file "$cert" >/dev/null 2>&1 || true
      fi
    done
  fi
  GRADLE_ARGS+=("-Djavax.net.ssl.trustStore=$TS"
                "-Djavax.net.ssl.trustStorePassword=changeit"
                "-Djavax.net.ssl.trustStoreType=JKS")
  export GRADLE_OPTS="${GRADLE_OPTS:-} -Djavax.net.ssl.trustStore=$TS -Djavax.net.ssl.trustStorePassword=changeit -Djavax.net.ssl.trustStoreType=JKS"
fi

# --- 编译(Gradle,签名配置在 build.gradle,同 debug.keystore) ---
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android \
    -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 \
    -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
./gradlew --console=plain assembleDebug "${GRADLE_ARGS[@]}"
APK="build/outputs/apk/debug/snowTouch-debug.apk"

if [ "${1:-}" = "--no-dist" ]; then
  echo "=== APK(--no-dist,不复制到 dist)==="
  ls -lh "$APK"
  exit 0
fi

VER="$(sed -n "s/.*versionName '\([^']*\)'.*/\1/p" build.gradle | head -1)"
mkdir -p dist
cp "$APK" "dist/snowTouch-$VER.apk"

echo "=== APK ==="
ls -lh "dist/snowTouch-$VER.apk"
sha256sum "dist/snowTouch-$VER.apk"
"$BT/aapt2" dump badging "dist/snowTouch-$VER.apk" > build/badging.txt
head -5 build/badging.txt
"$BT/apksigner" verify "dist/snowTouch-$VER.apk" && echo "签名验证 OK"
unzip -l "dist/snowTouch-$VER.apk" | grep -E "classes.*dex|lib/arm64|assets/"
