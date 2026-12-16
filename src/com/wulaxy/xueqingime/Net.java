package com.wulaxy.xueqingime;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;

/**
 * 统一网络层(2026-12-16):WebDAV/模型下载/翻译/云端纠错/检查更新
 * 全走 OkHttp,删掉手写 socket 协议与各处的 HttpURLConnection。
 * 这里只管客户端的公共配置,各调用方的语义(超时/重定向/续传/
 * 错误文案)仍留在各自类里,与迁移前一致。
 */
final class Net {
    // 全局共享连接池与调度器;各调用方 newBuilder 派生自己的超时配置,
    // 池子仍是同一个,不会每个请求新建连接池。
    private static final OkHttpClient BASE = new OkHttpClient.Builder()
            // 失败就报给调用方:续传保留 .part、翻译切备用服务等语义
            // 都靠"一次失败"触发,不能在底下偷偷重发请求。
            .retryOnConnectionFailure(false)
            .build();

    private Net() {}

    /** 跟随重定向的客户端(普通 GET/POST 用)。 */
    static OkHttpClient client(int connectMs, int readMs) {
        return client(connectMs, readMs, true);
    }

    /**
     * followRedirects=false 给要自己跟重定向的调用方:
     * WebDAV(跨 host 不带密码跟)与模型下载(重定向必须带 Range)。
     * https 降级 http 的重定向一律不跟(OkHttp 默认,这里写死防漂移)。
     */
    static OkHttpClient client(int connectMs, int readMs,
                               boolean followRedirects) {
        return BASE.newBuilder()
                .connectTimeout(connectMs, TimeUnit.MILLISECONDS)
                .readTimeout(readMs, TimeUnit.MILLISECONDS)
                // 旧实现是 socket 超时,读写同值;OkHttp 写超时默认
                // 只有 10s,不改的话大图 PUT/慢速上传会被误杀。
                .writeTimeout(readMs, TimeUnit.MILLISECONDS)
                .followRedirects(followRedirects)
                .followSslRedirects(false)
                .build();
    }

    /**
     * 建请求;地址解析不了抛 IOException(与旧 MalformedURLException
     * 同为 IOException,调用方的 catch 不用改)。
     */
    static Request.Builder request(String url) throws IOException {
        HttpUrl parsed = url == null ? null : HttpUrl.parse(url);
        if (parsed == null) throw new IOException("地址不对:" + url);
        return new Request.Builder().url(parsed);
    }
}
