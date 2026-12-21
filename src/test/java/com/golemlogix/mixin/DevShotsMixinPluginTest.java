package com.golemlogix.mixin;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class DevShotsMixinPluginTest {
    private String prevDevShots;
    private String prevWindow;

    @BeforeEach
    void saveProperties() {
        prevDevShots = System.getProperty(DevShotsFlags.DEVSHOTS_PROPERTY);
        prevWindow = System.getProperty(DevShotsFlags.DEVSHOTS_WINDOW_PROPERTY);
    }

    @AfterEach
    void restoreProperties() {
        restore(DevShotsFlags.DEVSHOTS_PROPERTY, prevDevShots);
        restore(DevShotsFlags.DEVSHOTS_WINDOW_PROPERTY, prevWindow);
    }

    private static void restore(String key, String value) {
        if (value == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, value);
        }
    }

    @Test
    void disabledByDefaultInProductionAndRunClient() {
        System.clearProperty(DevShotsFlags.DEVSHOTS_PROPERTY);
        assertFalse(DevShotsFlags.isDevShotsActive());
    }

    @Test
    void enabledStrictlyWhenDevShotsPropertyIsPresent() {
        System.setProperty(DevShotsFlags.DEVSHOTS_PROPERTY, "run/devshots/queue");
        assertTrue(DevShotsFlags.isDevShotsActive());

        System.setProperty(DevShotsFlags.DEVSHOTS_PROPERTY, "");
        assertTrue(DevShotsFlags.isDevShotsActive());
    }

    @Test
    void windowPlacementModeParsing() {
        System.clearProperty(DevShotsFlags.DEVSHOTS_WINDOW_PROPERTY);
        assertFalse(DevShotsFlags.isKeepWindow());
        assertFalse(DevShotsFlags.isSecondMonitorWindow());

        System.setProperty(DevShotsFlags.DEVSHOTS_WINDOW_PROPERTY, "keep");
        assertTrue(DevShotsFlags.isKeepWindow());
        assertFalse(DevShotsFlags.isSecondMonitorWindow());

        System.setProperty(DevShotsFlags.DEVSHOTS_WINDOW_PROPERTY, " KEEP ");
        assertTrue(DevShotsFlags.isKeepWindow());

        System.setProperty(DevShotsFlags.DEVSHOTS_WINDOW_PROPERTY, " second ");
        assertFalse(DevShotsFlags.isKeepWindow());
        assertTrue(DevShotsFlags.isSecondMonitorWindow());

        System.setProperty(DevShotsFlags.DEVSHOTS_WINDOW_PROPERTY, "offscreen");
        assertFalse(DevShotsFlags.isKeepWindow());
        assertFalse(DevShotsFlags.isSecondMonitorWindow());
    }

    @Test
    void mixinConfigAndBuildInvariantsKeepReleaseJarSafe() throws Exception {
        String mixinJson;
        try (InputStream in = DevShotsFlags.class.getResourceAsStream("/golem_logix.mixins.json")) {
            assertNotNull(in, "golem_logix.mixins.json must be on the classpath");
            mixinJson = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(mixinJson.contains("\"package\": \"com.golemlogix.mixin\""),
                "Mixins must live outside excluded com.golemlogix.devtest package");
        assertTrue(mixinJson.contains("\"plugin\": \"com.golemlogix.mixin.DevShotsMixinPlugin\""));
        assertFalse(mixinJson.contains("devtest"), "Mixin JSON must never reference excluded devtest classes");

        try (InputStream pluginCls = DevShotsFlags.class.getResourceAsStream("/com/golemlogix/mixin/DevShotsMixinPlugin.class")) {
            assertNotNull(pluginCls, "Compiled DevShotsMixinPlugin.class must be present on classpath");
        }

        Matcher m = Pattern.compile("\"(client\\.[A-Za-z0-9_]+)\"").matcher(mixinJson);
        int count = 0;
        while (m.find()) {
            count++;
            String relPath = "/com/golemlogix/mixin/" + m.group(1).replace('.', '/') + ".class";
            try (InputStream cls = DevShotsFlags.class.getResourceAsStream(relPath)) {
                assertNotNull(cls, "Compiled mixin class missing from classpath: " + relPath);
            }
        }
        assertEquals(3, count, "Expected Window, MouseHandler, and InputConstants client mixins");

        Path modsToml = Path.of("src/main/resources/META-INF/neoforge.mods.toml");
        if (Files.exists(modsToml)) {
            String toml = Files.readString(modsToml, StandardCharsets.UTF_8);
            assertTrue(toml.contains("config=\"golem_logix.mixins.json\""));
        }

        Path buildGradle = Path.of("build.gradle");
        if (Files.exists(buildGradle)) {
            String gradle = Files.readString(buildGradle, StandardCharsets.UTF_8);
            assertTrue(gradle.contains("earlyWindowControl = false"),
                    "build.gradle must disable FML early splash window focus-stealing for DevShots");
            assertFalse(gradle.contains("exclude 'com/golemlogix/mixin"),
                    "build.gradle must not exclude com/golemlogix/mixin from release jar");
        }
    }

    @Test
    void mixinTargetsMatchActualMinecraftBytecode() throws Exception {
        Path artifactsDir = Path.of("build/moddev/artifacts");
        if (!Files.isDirectory(artifactsDir)) {
            return;
        }
        Optional<Path> mergedJar;
        try (Stream<Path> s = Files.list(artifactsDir)) {
            mergedJar = s.filter(p -> p.getFileName().toString().endsWith("-merged.jar"))
                    .max(Comparator.comparing(p -> p.getFileName().toString()));
        }
        assertTrue(mergedJar.isPresent(), "Merged Minecraft artifact jar not found in build/moddev/artifacts");

        try (JarFile jar = new JarFile(mergedJar.get().toFile())) {
            ClassSummary window = readClass(jar, "com/mojang/blaze3d/platform/Window.class");
            assertTrue(window.fields.contains("handle:J"));
            assertTrue(window.fields.contains("windowedX:I"));
            assertTrue(window.fields.contains("windowedY:I"));
            assertTrue(window.fields.contains("x:I"));
            assertTrue(window.fields.contains("y:I"));
            assertTrue(window.fields.contains("focused:Z"));
            assertTrue(window.fields.contains("fullscreen:Z"));
            assertTrue(window.fields.contains("actuallyFullscreen:Z"));
            assertTrue(window.utf8Pool.contains("glfwGetPrimaryMonitor"));
            assertTrue(window.methods.contains("<init>(Lcom/mojang/blaze3d/platform/WindowEventHandler;Lcom/mojang/blaze3d/platform/DisplayData;Ljava/lang/String;Ljava/lang/String;Lcom/mojang/blaze3d/systems/GpuBackend;)V"));
            assertTrue(window.methods.contains("createGlfwWindow(IILjava/lang/String;JLcom/mojang/blaze3d/systems/GpuBackend;)J"));
            assertTrue(window.methods.contains("refreshFramebufferSize()V"));
            assertTrue(window.utf8Pool.contains("glfwCreateWindow"));
            assertTrue(window.utf8Pool.contains("(IILjava/lang/CharSequence;JJ)J"));

            ClassSummary mouse = readClass(jar, "net/minecraft/client/MouseHandler.class");
            assertTrue(mouse.fields.contains("mouseGrabbed:Z"));
            assertTrue(mouse.methods.contains("grabMouse()V"));
            assertTrue(mouse.methods.contains("releaseMouse()V"));

            ClassSummary input = readClass(jar, "com/mojang/blaze3d/platform/InputConstants.class");
            assertTrue(input.methods.contains("grabOrReleaseMouse(Lcom/mojang/blaze3d/platform/Window;IDD)V"));
        }
    }

    private record ClassSummary(Set<String> utf8Pool, Set<String> fields, Set<String> methods) {
    }

    private static ClassSummary readClass(JarFile jar, String entryName) throws Exception {
        JarEntry entry = jar.getJarEntry(entryName);
        assertNotNull(entry, "Missing class in Minecraft jar: " + entryName);
        try (DataInputStream in = new DataInputStream(jar.getInputStream(entry))) {
            assertEquals(0xCAFEBABE, in.readInt());
            in.readUnsignedShort(); // minor
            in.readUnsignedShort(); // major
            int cpCount = in.readUnsignedShort();
            String[] utf8 = new String[cpCount];
            Set<String> pool = new HashSet<>();
            for (int i = 1; i < cpCount; i++) {
                int tag = in.readUnsignedByte();
                switch (tag) {
                    case 1 -> {
                        utf8[i] = in.readUTF();
                        pool.add(utf8[i]);
                    }
                    case 3, 4, 9, 10, 11, 12, 17, 18 -> in.skipBytes(4);
                    case 5, 6 -> {
                        in.skipBytes(8);
                        i++;
                    }
                    case 7, 8, 16, 19, 20 -> in.skipBytes(2);
                    case 15 -> in.skipBytes(3);
                    default -> throw new IllegalStateException("Unknown CP tag: " + tag);
                }
            }
            in.skipBytes(6); // access, this, super
            int ifaces = in.readUnsignedShort();
            in.skipBytes(ifaces * 2);

            Set<String> fields = new HashSet<>();
            int fieldCount = in.readUnsignedShort();
            for (int i = 0; i < fieldCount; i++) {
                in.skipBytes(2); // access
                String name = utf8[in.readUnsignedShort()];
                String desc = utf8[in.readUnsignedShort()];
                fields.add(name + ":" + desc);
                skipAttributes(in);
            }

            Set<String> methods = new HashSet<>();
            int methodCount = in.readUnsignedShort();
            for (int i = 0; i < methodCount; i++) {
                in.skipBytes(2); // access
                String name = utf8[in.readUnsignedShort()];
                String desc = utf8[in.readUnsignedShort()];
                methods.add(name + desc);
                skipAttributes(in);
            }
            return new ClassSummary(pool, fields, methods);
        }
    }

    private static void skipAttributes(DataInputStream in) throws Exception {
        int attrCount = in.readUnsignedShort();
        for (int i = 0; i < attrCount; i++) {
            in.skipBytes(2); // name_index
            int len = in.readInt();
            in.skipNBytes(len);
        }
    }
}
