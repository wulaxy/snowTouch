#!/usr/bin/env bash
# snowTouch 一键构建:纯 Java,手工 aapt2/javac/d8/zipalign/apksigner,不用 Gradle。
# 缺什么下什么(工具链/词典/sherpa 原生库),已存在就跳过。产物 dist/snowTouch-0.0.42.apk
set -euo pipefail
cd "$(dirname "$0")"
ROOT="$PWD"
TC="$ROOT/../toolchain"
export JAVA_TOOL_OPTIONS="-Xmx512m"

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

# --- sherpa-onnx 原生库(arm64) ---
if [ ! -f libs/arm64-v8a/libsherpa-onnx-jni.so ]; then
  mkdir -p .cache libs/arm64-v8a
  [ -s .cache/sherpa.tar.bz2 ] || curl -sS -L -o .cache/sherpa.tar.bz2 \
    https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-v2.0.4-android.tar.bz2
  tar --no-same-owner -xjf .cache/sherpa.tar.bz2 -C .cache ./jniLibs/arm64-v8a
  cp .cache/jniLibs/arm64-v8a/*.so libs/arm64-v8a/
fi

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
if [ ! -s assets/pinyin.txt ] || [ ! -s assets/chars.txt ]; then
  mkdir -p .cache assets
  [ -s .cache/pinyin.txt ] || curl -sS -L -o .cache/pinyin.txt \
    https://raw.githubusercontent.com/mozillazg/pinyin-data/master/pinyin.txt
  [ -s .cache/jieba-dict.txt ] || curl -sS -L -o .cache/jieba-dict.txt \
    https://raw.githubusercontent.com/fxsjy/jieba/master/jieba/dict.txt
  # 通用规范汉字表8105字顺序表(国家字表,一级3500/二级3000/三级1605)
  [ -s .cache/tongyong8105.txt ] || curl -sS -L -o .cache/tongyong8105.txt \
    "https://raw.githubusercontent.com/iDvel/The-Table-of-General-Standard-Chinese-Characters/master/1-8105%E7%BA%AF%E6%B1%89%E5%AD%97%EF%BC%88%E6%8C%89%E9%A1%BA%E5%BA%8F%E6%8E%92%E5%88%97%EF%BC%89.txt"
  # 开源词频:essay-simp(LGPL-3.0)主排序 + 字幕口语词频(CC BY-SA 4.0)
  # 校准 + THUOCL IT(MIT)补词;缺了 gen_dict 会降级并警告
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

# --- 二元搭配表(LCCC-base 对话语料 MIT,离线统计,运行时查表) ---
if [ ! -s assets/bigram.txt ]; then
  mkdir -p .cache/lccc assets
  [ -s .cache/lccc/lccc_base_train.jsonl.gz ] || curl -sS -L \
    -o .cache/lccc/lccc_base_train.jsonl.gz \
    "https://huggingface.co/datasets/silver/lccc/resolve/main/lccc_base_train.jsonl.gz"
  python3 tools/gen_bigram.py
fi

# --- 编译 ---
rm -rf build && mkdir -p build/res build/classes build/gen dist
"$BT/aapt2" compile --dir res -o build/res
"$BT/aapt2" link -I "$ANDROID_JAR" --manifest AndroidManifest.xml \
  -A assets --java build/gen -o build/unsigned.apk build/res/*.flat

find src -name "*.java" > build/sources.txt
javac -encoding UTF-8 -source 11 -target 11 -bootclasspath "$ANDROID_JAR" \
  -d build/classes @build/sources.txt 2>/dev/null || \
javac -encoding UTF-8 --release 11 -cp "$ANDROID_JAR" \
  -d build/classes @build/sources.txt

"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output build \
  $(find build/classes -name "*.class")

# 把 dex 和 arm64 .so 塞进 apk
python3 - <<'PY'
import zipfile, os
src = "build/unsigned.apk"
tmp = "build/with-dex.apk"
with zipfile.ZipFile(src) as zin, zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as zout:
    for item in zin.infolist():
        zout.writestr(item, zin.read(item.filename))
    zout.write("build/classes.dex", "classes.dex")
    for name in sorted(os.listdir("libs/arm64-v8a")):
        if name.endswith(".so"):
            zout.write(os.path.join("libs/arm64-v8a", name),
                       "lib/arm64-v8a/" + name)
os.replace(tmp, src)
PY

# --- 对齐 + debug 签名 ---
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android \
    -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 \
    -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android \
  --key-pass pass:android --out dist/snowTouch-0.0.42.apk build/aligned.apk

echo "=== APK ==="
ls -lh dist/snowTouch-0.0.42.apk
sha256sum dist/snowTouch-0.0.42.apk
"$BT/aapt2" dump badging dist/snowTouch-0.0.42.apk > build/badging.txt
head -5 build/badging.txt
"$BT/apksigner" verify dist/snowTouch-0.0.42.apk && echo "签名验证 OK"
unzip -l dist/snowTouch-0.0.42.apk | grep -E "classes.dex|lib/arm64|assets/" 
