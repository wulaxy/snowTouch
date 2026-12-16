import re, os
base=os.path.expanduser("~/workspace/ime-v1/snowTouch")
out=os.path.join(base,"src/com/k2fsa/sherpa/onnx"); os.makedirs(out,exist_ok=True)
files=["OfflineRecognizer.kt","FeatureConfig.kt","QnnConfig.kt","KaldiModelConfig.kt","HomophoneReplacerConfig.kt"]
# 只取 OfflineRecognizer.kt 里 getOfflineModelConfig 之前的 data class
classes={}
for fn in files:
    txt=open(os.path.join(base,".cache","kt204",fn),encoding="utf-8").read()
    if fn=="OfflineRecognizer.kt": txt=txt.split("fun getOfflineModelConfig")[0]
    txt=re.sub(r"(var \w+: [\w<>]+) =\n\s+",r"\1 = ",txt)  # 多行声明合并(v1.1: cohereTranscribe 曾因此漏掉致 JNI 崩溃)
    for m in re.finditer(r"data class (\w+)\((.*?)\)\n",txt,re.S):
        name,body=m.group(1),m.group(2)
        if name=="OfflineRecognizerResult": continue
        fields=[]
        for line in body.splitlines():
            line=re.sub(r"//.*$","",line).strip().rstrip(",")
            fm=re.match(r"(?:var|val) (\w+): ([\w<>]+)(?: = (.+))?$",line)
            if fm: fields.append(fm.groups())
        classes[name]=fields
typemap={"String":"String","Int":"int","Float":"float","Boolean":"boolean","Long":"long"}
def default(t,d):
    if d is None: return {"String":'""',"int":"0","float":"0f","boolean":"false"}.get(t,f"new {t}()")
    d=d.strip()
    if d.endswith("f") and re.fullmatch(r"[\d.eE+-]+f",d): return d
    if re.fullmatch(r"\d+",d): return d
    if d in ("true","false"): return d
    if d.startswith('"'): return d
    if d.endswith("()"): return "new "+d
    return d
for name,fields in classes.items():
    lines=["package com.k2fsa.sherpa.onnx;","",
      "// 按 sherpa-onnx v2.0.4 官方 Kotlin API 的类名/字段名/类型等价生成的 Java 类,",
      "// 供纯 Java 工程调用其 JNI(libsherpa-onnx-jni.so)。上游 Apache-2.0。",
      f"public class {name} {{"]
    for fname,ftype,fdef in fields:
        jt=typemap.get(ftype,ftype)
        lines.append(f"    public {jt} {fname} = {default(jt,fdef)};")
    lines.append("}")
    open(os.path.join(out,name+".java"),"w").write("\n".join(lines)+"\n")
    print(name,len(fields))
