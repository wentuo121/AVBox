package com.github.tvbox.osc.mobile.ext.music;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * 从 classpath resources/music/ 加载前端资源。
 * 资源文件在构建时由 Gradle 从 src/main/assets/music/ 复制到 src/main/resources/music/，
 * 打包进插件 JAR 后由 DEX 编译器一并处理。
 */
public final class ResourceLoader {

    private ResourceLoader() {}

    public static byte[] read(String name) {
        String path = "music/" + name;
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        if (cl == null) cl = ResourceLoader.class.getClassLoader();
        try (InputStream is = cl.getResourceAsStream(path)) {
            if (is == null) {
                throw new RuntimeException("Resource not found: " + path);
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = is.read(buf)) > 0) baos.write(buf, 0, n);
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to load " + name, e);
        }
    }

    public static String readText(String name) {
        return new String(read(name), java.nio.charset.StandardCharsets.UTF_8);
    }

    public static byte[] readIndexHtml() { return read("index.html"); }
    public static byte[] readSdkJs() { return read("sdk.js"); }
}
