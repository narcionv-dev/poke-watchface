package com.kkabi.pokewatchface;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * WFF 패키지 검사 — APK 를 만들기 전에 aapt2 가 걸러 주는 것 중, 조용히 지나가기 쉬운 것들을
 * 단위 테스트로 먼저 잡는다. (앱 코드가 없는 리소스 전용 모듈이라 테스트는 Java 로 둔다.)
 *
 * <p>검사 항목 1) manifest 가 WFF 규격인지 (hasCode=false, format.version=2, service/activity 없음)
 * 2) watchface.xml 이 well-formed 이고 참조하는 리소스가 모두 res/ 에 있는지 3) 리소스 파일 이름이
 * aapt2 규칙(소문자·숫자·밑줄, 숫자로 시작 금지)을 지키는지 4) BitmapFont 글리프 상자 높이가 모두
 * 같은지 (베이스라인 정렬이 깨지면 기기에서 기호가 엉뚱한 높이에 붙는다)
 */
public class WffSkeletonTest {

    private static final File RES = new File("src/main/res");
    private static final File MANIFEST = new File("src/main/AndroidManifest.xml");
    private static final File WATCHFACE = new File(RES, "raw/watchface.xml");

    @Test
    public void manifestIsWatchFaceFormatOnly() throws Exception {
        // 주석 안의 예시 태그에 걸리지 않도록 주석을 걷어 내고 본다.
        String text = read(MANIFEST).replaceAll("(?s)<!--.*?-->", "");
        assertTrue("android:hasCode=\"false\" 필요", text.contains("android:hasCode=\"false\""));
        assertTrue(
                "WFF 포맷 버전 프로퍼티 필요",
                text.contains("com.google.wear.watchface.format.version"));
        assertTrue("uses-feature android.hardware.type.watch 필요", text.contains("android.hardware.type.watch"));
        assertFalse("예전 방식 WatchFaceService(<service>)는 없어야 한다", text.contains("<service"));
        assertFalse("안내 화면용 <activity> 는 없어야 한다", text.contains("<activity"));
    }

    @Test
    public void formatVersionIsTwo() throws Exception {
        Document doc = parse(MANIFEST);
        NodeList props = doc.getElementsByTagName("property");
        String version = null;
        for (int i = 0; i < props.getLength(); i++) {
            Element el = (Element) props.item(i);
            if ("com.google.wear.watchface.format.version".equals(el.getAttribute("android:name"))) {
                version = el.getAttribute("android:value");
            }
        }
        assertEquals("WFF 포맷 버전", "2", version);
    }

    @Test
    public void watchFaceXmlIsWellFormed() throws Exception {
        Document doc = parse(WATCHFACE);
        assertEquals("root", "WatchFace", doc.getDocumentElement().getTagName());
        assertEquals("450", doc.getDocumentElement().getAttribute("width"));
        assertEquals("450", doc.getDocumentElement().getAttribute("height"));
    }

    @Test
    public void everyReferencedDrawableExists() throws Exception {
        Document doc = parse(WATCHFACE);
        List<String> missing = new ArrayList<>();
        collect(doc.getDocumentElement(), missing);
        assertTrue("없는 리소스 참조: " + missing, missing.isEmpty());
    }

    @Test
    public void resourceFileNamesFollowAaptRules() {
        List<String> bad = new ArrayList<>();
        Pattern ok = Pattern.compile("[a-z][a-z0-9_]*");
        collectBadNames(new File(RES, "drawable-nodpi"), ok, bad);
        assertTrue("aapt2 리소스 이름 규칙 위반: " + bad, bad.isEmpty());
    }

    @Test
    public void bitmapFontGlyphsShareOneBoxHeight() throws Exception {
        Document doc = parse(WATCHFACE);
        NodeList chars = doc.getElementsByTagName("Character");
        assertTrue("BitmapFont Character 가 있어야 한다", chars.getLength() > 0);
        int boxHeight = -1;
        for (int i = 0; i < chars.getLength(); i++) {
            Element el = (Element) chars.item(i);
            int h = Integer.parseInt(el.getAttribute("height"));
            if (boxHeight < 0) {
                boxHeight = h;
            }
            assertEquals("글리프 상자 높이는 모두 같아야 한다 (" + el.getAttribute("name") + ")", boxHeight, h);
        }
    }

    @Test
    public void everyBitmapFontCharacterHasSprites() {
        // 1·2세대 54종 × 2프레임 = 108장이 모두 들어 있어야 까바 쪽에서 마릿수를 늘릴 수 있다.
        File[] files = new File(RES, "drawable-nodpi").listFiles((dir, name) -> name.startsWith("spr_"));
        assertTrue("포켓몬 스프라이트가 108장보다 적다: " + (files == null ? 0 : files.length),
                files != null && files.length >= 108);
    }

    private static void collect(Element el, List<String> missing) {
        NamedNodeMap attrs = el.getAttributes();
        for (int i = 0; i < attrs.getLength(); i++) {
            Node attr = attrs.item(i);
            if (!"resource".equals(attr.getNodeName())) {
                continue;
            }
            String ref = attr.getNodeValue();
            // "[COMPLICATION…]" 같은 데이터 소스 참조는 리소스가 아니다.
            if (ref.startsWith("[")) {
                continue;
            }
            String name = ref.startsWith("@drawable/") ? ref.substring("@drawable/".length()) : ref;
            if (!new File(RES, "drawable-nodpi/" + name + ".png").isFile()
                    && !new File(RES, "drawable/" + name + ".png").isFile()) {
                missing.add(name);
            }
        }
        NodeList children = el.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            if (children.item(i) instanceof Element) {
                collect((Element) children.item(i), missing);
            }
        }
    }

    private static void collectBadNames(File dir, Pattern ok, List<String> bad) {
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File f : files) {
            String name = f.getName();
            if (f.isDirectory()) {
                collectBadNames(f, ok, bad);
                continue;
            }
            int dot = name.lastIndexOf('.');
            String base = dot > 0 ? name.substring(0, dot) : name;
            if (!ok.matcher(base).matches() || !name.equals(name.toLowerCase(java.util.Locale.ROOT))) {
                bad.add(name);
            }
        }
    }

    private static Document parse(File file) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        return f.newDocumentBuilder().parse(file);
    }

    private static String read(File file) throws Exception {
        return new String(java.nio.file.Files.readAllBytes(file.toPath()), java.nio.charset.StandardCharsets.UTF_8);
    }
}
