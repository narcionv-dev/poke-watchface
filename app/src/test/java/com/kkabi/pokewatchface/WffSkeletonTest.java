package com.kkabi.pokewatchface;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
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
 *
 * <p>2.2.1 (versionCode 9) — 모던 픽셀·파스텔 리디자인: 110px 시간 · 35px 날짜 · 하단 정보의 픽셀
 * 아이콘(해·배터리·발도장).
 *
 * <p>2.2.2 (versionCode 10) — 84px 스프라이트 · 12시간제 기본(앞자리 0 생략 · 오른쪽 위 AM/PM) ·
 * 꾸미기 '24시간제' 토글을 검사한다.
 *
 * <p>2.2.3 (versionCode 11) — 시간 숫자가 위아래로 크게(진폭 11~12.6px · 왕복 22~25px) 움직이고,
 * 그만큼 하단 날씨·걸음수 줄이 6px 내려가 숫자와 겹치지 않는지 검사한다.
 *
 * <p>2.3.0 (versionCode 12) — 포켓몬을 54종에서 96종으로 늘리고, 무리를 다섯(10~11마리)에서
 * 여섯(16마리씩)으로 바꿨다. 반지름 밴드는 126~183px, 스프라이트는 84px 그대로다.
 * 6 의 배(아래 동그라미)가 끊겨 보이던 글리프도 닫은 뒤 다시 구웠다.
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
        // 1·2세대 96종 × 2프레임 = 192장이 모두 들어 있어야 까바 쪽에서 마릿수를 늘릴 수 있다.
        File[] files = new File(RES, "drawable-nodpi").listFiles((dir, name) -> name.startsWith("spr_"));
        assertTrue("포켓몬 스프라이트가 192장보다 적다: " + (files == null ? 0 : files.length),
                files != null && files.length >= 192);
    }


    // ------------------------------------------------------------------
    // 2.0 — 무대(54종 · 네 무리), 시간 숫자 자리별 색, 요일, AOD
    // ------------------------------------------------------------------

    @Test
    public void dialHasNoBezelRingOrIndexTicks() throws Exception {
        // 2.1 — 바깥 베젤 링(금·은 스윕 두 줄)과 60칸 눈금을 걷어내고 OLED 다크 다이얼만 남긴다.
        Document doc = parse(WATCHFACE);
        assertNull("index_ticks 묶음은 없어야 한다", group(doc, "index_ticks"));
        assertEquals("눈금 선(Line)은 하나도 없어야 한다", 0, doc.getElementsByTagName("Line").getLength());
        Element scene = (Element) doc.getElementsByTagName("Scene").item(0);
        List<Element> parts = children(scene, "PartDraw");
        assertEquals("다이얼은 방사형 그라데이션 PartDraw 하나뿐이어야 한다", 1, parts.size());
        Element dial = parts.get(0);
        assertEquals(1, children(children(dial, "Ellipse").get(0), "Fill").size());
        Element gradient = children(children(children(dial, "Ellipse").get(0), "Fill").get(0),
                "RadialGradient").get(0);
        assertEquals("가운데로 번지는 딥 네이비",
                "#ff121c31 #ff0a0f1b #ff05080f #ff03050a", gradient.getAttribute("colors"));
        assertEquals("링·눈금 색(SweepGradient)은 남지 않는다", 0,
                doc.getElementsByTagName("SweepGradient").getLength());
    }

    @Test
    public void stageHasSixHerdsOfSixteen() throws Exception {
        Document doc = parse(WATCHFACE);
        Element stage = group(doc, "pokemon_stage");
        assertNotNull("pokemon_stage 묶음이 있어야 한다", stage);
        List<Element> conditions = children(stage, "Condition");
        assertEquals(1, conditions.size());
        List<Element> compares = children(conditions.get(0), "Compare");
        assertEquals("무리 여섯 개(16초씩 교대)를 기대한다", 6, compares.size());

        Set<String> all = new TreeSet<>();
        for (Element compare : compares) {
            Element herd = children(compare, "Group").get(0);
            List<Element> parts = children(herd, "PartAnimatedImage");
            assertEquals("무리마다 16마리여야 한다", 16, parts.size());
            for (Element part : parts) {
                assertTrue("같은 종이 두 무리에 나오면 안 된다: " + part.getAttribute("name"),
                        all.add(part.getAttribute("name")));
            }
        }
        assertEquals("1·2세대 96종이 모두 무대에 있어야 한다", 96, all.size());
    }

    @Test
    public void herdSwitchIsDrivenByMinuteAndSecond() throws Exception {
        Document doc = parse(WATCHFACE);
        Element stage = group(doc, "pokemon_stage");
        Element condition = children(stage, "Condition").get(0);
        List<Element> expressions = children(children(condition, "Expressions").get(0), "Expression");
        assertEquals(6, expressions.size());
        for (Element expression : expressions) {
            String text = expression.getTextContent();
            assertTrue("시간 기반이어야 한다: " + text,
                    text.contains("[MINUTE]") && text.contains("[SECOND]") && text.contains("% 6 =="));
        }
    }

    @Test
    public void everySpriteIsATwoFrameSequenceAtFourFps() throws Exception {
        Document doc = parse(WATCHFACE);
        NodeList parts = doc.getElementsByTagName("PartAnimatedImage");
        assertEquals(96, parts.getLength());
        for (int i = 0; i < parts.getLength(); i++) {
            Element part = (Element) parts.item(i);
            String name = part.getAttribute("name");
            assertEquals("스프라이트는 84×84", "84", part.getAttribute("width"));
            assertEquals("84", part.getAttribute("height"));
            List<Element> controllers = children(part, "AnimationController");
            assertEquals(1, controllers.size());
            assertEquals("ON_VISIBLE", controllers.get(0).getAttribute("play"));
            assertEquals("TRUE", controllers.get(0).getAttribute("repeat"));
            List<Element> sequences = children(part, "SequenceImages");
            assertEquals(1, sequences.size());
            assertEquals("4fps", "4", sequences.get(0).getAttribute("frameRate"));
            List<Element> images = children(sequences.get(0), "Image");
            assertEquals(2, images.size());
            assertTrue(images.get(0).getAttribute("resource").endsWith("_0"));
            assertTrue(images.get(1).getAttribute("resource").endsWith("_1"));
        }
    }

    @Test
    public void everySpriteMovesInItsOwnWayAndFacesItsTravel() throws Exception {
        Document doc = parse(WATCHFACE);
        NodeList parts = doc.getElementsByTagName("PartAnimatedImage");
        for (int i = 0; i < parts.getLength(); i++) {
            Element part = (Element) parts.item(i);
            String where = part.getAttribute("name");
            String x = transform(part, "x");
            String y = transform(part, "y");
            String scaleX = transform(part, "scaleX");
            // 상자 좌상단(183 = 225 - 42) + 반지름 파동 + 각도 → 사인/코사인으로 돈다
            assertTrue(where + " x 는 183(상자 좌상단)에서 시작해야 한다: " + x,
                    x.startsWith("183 + ("));
            assertTrue(where + " x 에 반지름 파동(R0 + A * sin) 이 있어야 한다",
                    x.matches("^183 \\+ \\([0-9.]+ \\+ [0-9.]+ \\* sin\\(rad\\(.*"));
            assertTrue(where + " x 는 각도(사인)로 움직인다", x.contains("* sin(rad("));
            assertTrue(where + " y 는 각도(코사인)로 움직인다", y.contains("* cos(rad("));
            assertTrue(where + " y 에 홉이 있어야 한다", y.contains("- (") && y.contains("sin(rad("));
            // scaleX = 실제 진행 방향(dx/dt) 부호. 원본 그림이 왼쪽을 보므로 오른쪽 진행이 −1
            assertTrue(where + " scaleX 는 dx/dt 부호로 정해야 한다: " + scaleX,
                    scaleX.contains("cos(rad(") && scaleX.contains(" > 0 ? -1.0 : 1.0"));
            assertTrue(where + " 는 연속 시간([MINUTE]*60 + 초)으로 움직여야 한다",
                    x.contains("[MINUTE]") && x.contains("[SECOND_MILLISECOND]"));
        }
    }

    @Test
    public void orbitRadiusUsesTheWideFreeBand() throws Exception {
        // 2.3.0 — 96종을 16마리씩 여섯 무리로 늘리며 반지름 밴드를 126~183px 로 넓혔다
        // (까바 지시 "반지름 126~183px"). 파동의 끝(R0 ± A)은 126~183 안이고, 진폭은
        // 아이마다 16~22px 로 크게 다르다. 상자(84px) 모서리는 원(225)에 닿을 수 있지만
        // 그 모서리는 투명하고, **잉크**가 가장자리 2px 안쪽에 머무는지는
        // tools/wff_check.py 가 실제 스프라이트 잉크로 확인한다.
        Document doc = parse(WATCHFACE);
        NodeList parts = doc.getElementsByTagName("PartAnimatedImage");
        Pattern radius = Pattern.compile(
                "^183 \\+ \\(([0-9.]+) \\+ ([0-9.]+) \\* sin\\(rad\\(");
        double minAmp = 1e9;
        double maxAmp = 0.0;
        double innermost = 1e9;
        double outermost = 0.0;
        Set<String> amplitudes = new TreeSet<>();
        for (int i = 0; i < parts.getLength(); i++) {
            Element part = (Element) parts.item(i);
            Matcher m = radius.matcher(transform(part, "x"));
            assertTrue("반지름 식을 읽지 못했다: " + part.getAttribute("name"), m.find());
            double r0 = Double.parseDouble(m.group(1));
            double amp = Double.parseDouble(m.group(2));
            assertTrue(part.getAttribute("name") + " 반지름 안쪽 끝이 125px 미만: " + (r0 - amp),
                    r0 - amp >= 125.0);
            assertTrue(part.getAttribute("name") + " 반지름 바깥쪽 끝이 183px 초과: " + (r0 + amp),
                    r0 + amp <= 183.5);
            assertTrue(part.getAttribute("name") + " 진폭이 15px 미만: " + amp, amp >= 15.0);
            assertTrue(part.getAttribute("name") + " 진폭이 28px 초과: " + amp, amp <= 28.0);
            minAmp = Math.min(minAmp, amp);
            maxAmp = Math.max(maxAmp, amp);
            innermost = Math.min(innermost, r0 - amp);
            outermost = Math.max(outermost, r0 + amp);
            amplitudes.add(String.valueOf(Math.round(amp)));
        }
        assertTrue("진폭이 한두 가지면 다 같이 움직인다: " + amplitudes, amplitudes.size() >= 4);
        assertTrue("진폭의 폭이 좁다: " + minAmp + "~" + maxAmp, maxAmp - minAmp >= 4.0);
        assertTrue("시계 근처까지 들어오는 아이가 없다: " + innermost, innermost <= 128.0);
        assertTrue("바깥까지 나가는 아이가 없다: " + outermost, outermost >= 178.0);
        assertTrue("스프라이트 상자가 원형 가장자리를 넘는다: " + outermost, outermost + 42.0 <= 225.0);
    }

    @Test
    public void twoRoamersPerHerdRunOppositeWays() throws Exception {
        // 2.2+ — 무리마다 로밍이 두 마리, 서로 반대 방향으로 큰 원을 돈다.
        Document doc = parse(WATCHFACE);
        List<Element> parts = iterable(doc.getElementsByTagName("PartAnimatedImage"));
        int roaming = 0;
        int clockwise = 0;
        int counter = 0;
        for (Element part : parts) {
            String x = transform(part, "x");
            int angleAt = x.lastIndexOf("* sin(rad(") + "* sin(rad(".length();
            String angle = x.substring(angleAt);
            if (angle.matches("^-?[0-9.]+ \\* \\(.*")) {
                roaming++;
                if (angle.startsWith("-")) {
                    counter++;
                } else {
                    clockwise++;
                }
            }
        }
        assertTrue("로밍이 무리마다 두 마리(모두 12마리)여야 한다: " + roaming, roaming >= 12);
        assertTrue("시계 방향 로밍이 없다", clockwise >= 4);
        assertTrue("반시계 방향 로밍이 없다", counter >= 4);
    }

    @Test
    public void pokemonStageIsDrawnBehindTheClockText() throws Exception {
        // 포켓몬이 시간 숫자 코앞까지 들어와도 숫자·날짜·아이콘이 가려지지 않도록
        // pokemon_stage 는 text_layer·time_layer 보다 **먼저**(뒤에) 선언돼야 한다.
        Document doc = parse(WATCHFACE);
        int stage = groupIndex(doc, "pokemon_stage");
        int text = groupIndex(doc, "text_layer");
        int time = groupIndex(doc, "time_layer");
        assertTrue("pokemon_stage 묶음이 없다", stage >= 0);
        assertTrue("text_layer 묶음이 없다", text >= 0);
        assertTrue("time_layer 묶음이 없다", time >= 0);
        assertTrue("pokemon_stage 는 text_layer 보다 먼저(뒤에 그려져야 한다)", stage < text);
        assertTrue("pokemon_stage 는 time_layer 보다 먼저(뒤에 그려져야 한다)", stage < time);
    }

    @Test
    public void movementIsActuallyVaried() throws Exception {
        Document doc = parse(WATCHFACE);
        List<Element> parts = iterable(doc.getElementsByTagName("PartAnimatedImage"));

        Set<String> speeds = new TreeSet<>();
        Set<String> hopRates = new TreeSet<>();
        Set<String> radiusRates = new TreeSet<>();
        int roaming = 0;
        int pacing = 0;
        for (Element part : parts) {
            String x = transform(part, "x");
            // 각도 식 = x 의 마지막 "sin(rad(" 뒤
            int angleAt = x.lastIndexOf("* sin(rad(") + "* sin(rad(".length();
            String angle = x.substring(angleAt);
            if (angle.matches("^-?[0-9.]+ \\* \\(.*")) {
                roaming++;
                speeds.add(angle.substring(0, angle.indexOf(" * ")));
            } else {
                pacing++;
                assertTrue("산책은 삼각파(|fract|)로 제자리 호를 왕복해야 한다: " + angle,
                        angle.contains("abs(fract("));
            }
            Matcher hop = Pattern.compile("sin\\(rad\\(([0-9.]+) \\* \\(")
                    .matcher(transform(part, "y"));
            while (hop.find()) {
                hopRates.add(hop.group(1));
            }
            Matcher wave = Pattern.compile("sin\\(rad\\(([0-9.]+) \\* \\(")
                    .matcher(x);
            if (wave.find()) {
                radiusRates.add(wave.group(1));
            }
        }
        assertTrue("한 바퀴 크게 도는 로밍이 무리마다 있어야 한다", roaming >= 5);
        assertTrue("제 호를 왕복하는 산책이 대부분이어야 한다", pacing >= 30);
        assertTrue("로밍 속도가 한 가지면 회전목마와 같다: " + speeds, speeds.size() >= 2);
        assertTrue("시계·반시계가 섞여야 한다: " + speeds, speeds.contains("-12") || speeds.contains("-18")
                || speeds.contains("-24"));
        assertTrue("홉 주기가 아이마다 달라야 한다: " + hopRates, hopRates.size() >= 3);
        assertTrue("반지름 파동 주기가 아이마다 달라야 한다: " + radiusRates, radiusRates.size() >= 3);
    }

    @Test
    public void everyFrequencyKeepsTheSixtySecondCycle() throws Exception {
        // 60초 경계에서 값이 튀지 않으려면 주파수는 6°/s 의 배수, 삼각파 주기는 60의 약수여야 한다.
        Document doc = parse(WATCHFACE);
        NodeList parts = doc.getElementsByTagName("PartAnimatedImage");
        Pattern rate = Pattern.compile("rad\\(([0-9.]+) \\* \\(");
        Pattern period = Pattern.compile("fract\\(\\(\\[MINUTE\\] \\* 60 \\+ \\[SECOND_MILLISECOND\\]\\) / ([0-9.]+)");
        for (int i = 0; i < parts.getLength(); i++) {
            Element part = (Element) parts.item(i);
            String text = transform(part, "x") + " " + transform(part, "y")
                    + " " + transform(part, "scaleX") + " " + transform(part, "angle");
            Matcher wave = rate.matcher(text);
            while (wave.find()) {
                double r = Double.parseDouble(wave.group(1));
                assertEquals("주파수는 6°/s 의 배수여야 한다: " + r, 0.0, r % 6.0, 1e-9);
            }
            Matcher swing = period.matcher(text);
            while (swing.find()) {
                double p = Double.parseDouble(swing.group(1));
                assertEquals("삼각파 주기는 60의 약수여야 한다: " + p, 0.0, 60.0 % p, 1e-9);
            }
        }
    }

    @Test
    public void stageAndTextAreHiddenInAmbient() throws Exception {
        Document doc = parse(WATCHFACE);
        for (String name : new String[]{"pokemon_stage", "text_layer", "time_layer"}) {
            Element group = group(doc, name);
            assertNotNull(name + " 묶음", group);
            List<Element> variants = children(group, "Variant");
            assertEquals(1, variants.size());
            assertEquals("AMBIENT", variants.get(0).getAttribute("mode"));
            assertEquals("alpha", variants.get(0).getAttribute("target"));
            assertEquals("0", variants.get(0).getAttribute("value"));
        }
    }

    @Test
    public void timeIsDrawnDigitByDigitWithThemeColors() throws Exception {
        Document doc = parse(WATCHFACE);
        String[][] expected = {
                {"digit_h1", "[CONFIGURATION.timeColor.0]"},
                {"digit_h2", "[CONFIGURATION.timeColor.1]"},
                {"colon", "[CONFIGURATION.timeColor.4]"},
                {"digit_m1", "[CONFIGURATION.timeColor.2]"},
                {"digit_m2", "[CONFIGURATION.timeColor.3]"},
        };
        for (String[] pair : expected) {
            Element part = partByName(doc, pair[0]);
            assertNotNull(pair[0], part);
            // 색은 바깥 PartText/PartImage 의 tintColor 로만 준다 (WFF v2 가 실제로 따르는 자리)
            assertEquals(pair[0] + " tintColor", pair[1], part.getAttribute("tintColor"));
        }
        // 시 자리는 12시간제 [HOUR_1_12] / 24시간제 [HOUR_0_23], 분은 [MINUTE] 을 나눠 그린다
        String all = read(WATCHFACE);
        for (String piece : new String[]{"[HOUR_1_12]", "floor([HOUR_0_23] / 10)",
                "[HOUR_0_23] % 10", "floor([MINUTE] / 10)", "[MINUTE] % 10"}) {
            assertTrue("자리 식이 없다: " + piece, all.contains(piece));
        }
    }

    @Test
    public void timeColorComesFromPartTintNotBitmapFont() throws Exception {
        // 실기기 회귀 (2.2+): <BitmapFont color="[CONFIGURATION.timeColor.N]"> 는 WFF v2 기기에서
        // 지원되지 않아(포맷 v4부터) 숫자가 통째로 투명하게 사라졌다. 색은 PartText 의 tintColor 로
        // 주고, BitmapFont 안쪽은 리터럴 흰색만 둔다. 어느 BitmapFont 도 CONFIGURATION 색을 쓰면 안 된다.
        Document doc = parse(WATCHFACE);
        String text = read(WATCHFACE).replaceAll("(?s)<!--.*?-->", "");
        assertFalse("BitmapFont color 에 CONFIGURATION 참조가 남아 있다 — 실기기에서 안 보인다",
                text.contains("color=\"[CONFIGURATION"));
        NodeList fonts = doc.getElementsByTagName("BitmapFont");
        for (int i = 0; i < fonts.getLength(); i++) {
            Element font = (Element) fonts.item(i);
            String color = font.getAttribute("color");
            // <BitmapFonts> 정의(<BitmapFont name="crayon">)는 색이 없다 — 기본 흰색이다.
            if (color.isEmpty()) {
                continue;
            }
            assertTrue("BitmapFont 색은 리터럴이어야 한다: " + color, color.matches("#[0-9a-fA-F]{6,8}"));
        }
        for (String name : new String[]{"digit_h1", "digit_h2", "digit_m1", "digit_m2"}) {
            Element part = partByName(doc, name);
            Element font = (Element) children(part, "Text").get(0)
                    .getElementsByTagName("BitmapFont").item(0);
            assertEquals(name + " BitmapFont 는 흰색 위에 tintColor 로 색을 입힌다",
                    "#ffffffff", font.getAttribute("color"));
            assertTrue(name + " tintColor 가 없다", part.hasAttribute("tintColor"));
        }
    }

    @Test
    public void colonIsDrawnNotJustAMask() throws Exception {
        // renderMode="MASK" 는 알파 마스크로만 쓰여 화면에 안 그려진다 — 콜론이 사라지던 원인.
        Document doc = parse(WATCHFACE);
        Element colon = partByName(doc, "colon");
        assertNotNull("colon", colon);
        assertEquals("콜론은 PartImage", "PartImage", colon.getTagName());
        assertFalse("renderMode 는 없어야 한다 (MASK 면 안 보인다)", colon.hasAttribute("renderMode"));
        assertEquals("[CONFIGURATION.timeColor.4]", colon.getAttribute("tintColor"));
        List<Element> images = children(colon, "Image");
        assertEquals(1, images.size());
        assertEquals("glyph_colon_v0", images.get(0).getAttribute("resource"));
    }

    @Test
    public void colorConfigurationOffersCrayonAndWhite() throws Exception {
        Document doc = parse(WATCHFACE);
        NodeList list = doc.getElementsByTagName("ColorConfiguration");
        assertEquals(1, list.getLength());
        Element config = (Element) list.item(0);
        assertEquals("timeColor", config.getAttribute("id"));
        assertEquals("crayon", config.getAttribute("defaultValue"));
        List<Element> options = children(config, "ColorOption");
        assertEquals(2, options.size());
        for (Element option : options) {
            String[] colors = option.getAttribute("colors").trim().split("\\s+");
            assertEquals("자리 다섯 개(시·분 네 자리 + 콜론)만큼 색이 필요하다", 5, colors.length);
            if ("white".equals(option.getAttribute("id"))) {
                for (String c : colors) {
                    assertEquals("화이트는 크림 단색", "#fffff6e0", c);
                }
            }
        }
    }

    @Test
    public void interactiveTimeWobblesButAmbientTimeDoesNot() throws Exception {
        Document doc = parse(WATCHFACE);
        for (String name : new String[]{"digit_h1", "digit_h2", "colon", "digit_m1", "digit_m2",
                "ampm"}) {
            Element part = partByName(doc, name);
            for (String target : new String[]{"x", "y", "angle"}) {
                String value = transform(part, target);
                assertTrue(name + " " + target + " 흔들림이 없다", value.contains("sin(rad("));
                assertTrue(name + " " + target + " 은 초 단위로 움직인다",
                        value.contains("[SECOND_MILLISECOND]"));
            }
        }
        // AOD 시간은 흔들림 없는 한 벌 — Transform 이 없고 AMBIENT 에서만 alpha 255.
        // 2.2.2 — hourFormat 은 리터럴 enum 이라 식을 못 써서 12/24 두 벌을 조건으로 가른다.
        NodeList clocks = doc.getElementsByTagName("DigitalClock");
        assertEquals("AOD 시계는 12시간제·24시간제 두 벌", 2, clocks.getLength());
        Set<String> formats = new TreeSet<>();
        for (int i = 0; i < clocks.getLength(); i++) {
            Element clock = (Element) clocks.item(i);
            NodeList timeTexts = clock.getElementsByTagName("TimeText");
            assertEquals(1, timeTexts.getLength());
            Element timeText = (Element) timeTexts.item(0);
            assertEquals("Transform 이 없어야 한다", 0, children(timeText, "Transform").size());
            assertEquals("0", timeText.getAttribute("alpha"));
            Element variant = children(timeText, "Variant").get(0);
            assertEquals("AMBIENT", variant.getAttribute("mode"));
            assertEquals("255", variant.getAttribute("value"));
            assertFalse("AOD 시간은 흔들리지 않는다", timeText.getTextContent().contains("SECOND"));
            formats.add(timeText.getAttribute("hourFormat"));
        }
        assertEquals("AOD 는 12시간제와 24시간제를 모두 갖는다", "12 24", String.join(" ", formats));
    }

    @Test
    public void timeDigitsBounceUpAndDownBoldly() throws Exception {
        // 2.2.3 — 까바 요청 "글씨 더 크게 움직이게 해줘 위아래로"(숫자).
        // 자리마다 y 진폭이 10~13px (한 자리가 위아래로 20~26px) 이고, x·기울기는 예전처럼 조용하다.
        Document doc = parse(WATCHFACE);
        double maxAy = 0;
        for (String name : new String[]{"digit_h1", "digit_h2", "colon", "digit_m1", "digit_m2", "ampm"}) {
            Element part = partByName(doc, name);
            String y = transform(part, "y");
            Matcher ay = Pattern.compile("\\+ ([0-9.]+) \\* sin\\(rad\\(").matcher(y);
            assertTrue(name + " y 흔들림 식을 못 읽었다: " + y, ay.find());
            double amp = Double.parseDouble(ay.group(1));
            assertTrue(name + " 위아래 진폭이 작다: " + amp, amp >= 10.0 && amp <= 13.0);
            maxAy = Math.max(maxAy, amp);

            String x = transform(part, "x");
            Matcher ax = Pattern.compile("\\+ ([0-9.]+) \\* sin\\(rad\\(").matcher(x);
            assertTrue(name + " x 흔들림 식을 못 읽었다: " + x, ax.find());
            assertTrue(name + " 좌우로 너무 많이 움직인다", Double.parseDouble(ax.group(1)) <= 1.5);
        }

        // 숫자가 아래로 내려와도 하단 두 줄(26px)의 잉크 위와 겹치지 않아야 한다.
        // 글리프 잉크는 97 상자 중 89 까지 → 110px 숫자의 잉크 바닥은 172 + 110*89/97 ≈ 272.9
        double inkBottom = 172 + 110 * 89.0 / 97.0;
        int infoTop = Integer.MAX_VALUE;
        NodeList all = doc.getElementsByTagName("PartText");
        for (int i = 0; i < all.getLength(); i++) {
            Element el = (Element) all.item(i);
            if ("26".equals(el.getAttribute("height"))) {
                infoTop = Math.min(infoTop, Integer.parseInt(el.getAttribute("y")));
            }
        }
        assertTrue("하단 정보 줄을 찾지 못했다", infoTop != Integer.MAX_VALUE);
        assertTrue("숫자가 날씨·걸음수 줄과 겹친다: " + (infoTop - inkBottom - maxAy) + "px",
                inkBottom + maxAy + 1.0 <= infoTop);
    }

    @Test
    public void weekdayIsPickedByDayOfWeekNumber() throws Exception {
        String text = read(WATCHFACE);
        assertFalse("기기 언어에 따라 달라지는 [DAY_OF_WEEK_S] 는 쓰지 않는다",
                text.replaceAll("(?s)<!--.*?-->", "").contains("[DAY_OF_WEEK_S]"));

        Document doc = parse(WATCHFACE);
        List<Element> compares = new ArrayList<>();
        NodeList conditions = doc.getElementsByTagName("Condition");
        for (int i = 0; i < conditions.getLength(); i++) {
            Element condition = (Element) conditions.item(i);
            for (Element compare : children(condition, "Compare")) {
                String expr = compare.getAttribute("expression");
                if (expr.startsWith("wd_")) {
                    compares.add(compare);
                }
            }
        }
        assertEquals("일~토 일곱 갈래", 7, compares.size());
        Set<String> weekdays = new TreeSet<>();
        Set<String> numbers = new TreeSet<>();
        for (Element compare : compares) {
            String body = compare.getTextContent();
            Matcher m = Pattern.compile("\\((.)\\)").matcher(body);
            assertTrue("요일 글자가 없다", m.find());
            weekdays.add(m.group(1));
        }
        for (Element condition : iterable(conditions)) {
            for (Element expression : children(children(condition, "Expressions").get(0), "Expression")) {
                Matcher m = Pattern.compile("\\[DAY_OF_WEEK\\] == ([1-7])").matcher(expression.getTextContent());
                if (m.find()) {
                    numbers.add(m.group(1));
                }
            }
        }
        assertEquals("월화수목금토일 모두", "금목수월일토화", String.join("", weekdays));
        assertEquals("1~7 모두", "1234567", String.join("", numbers));
    }

    @Test
    public void watchFaceIsEditableForTheColorOption() throws Exception {
        String info = read(new File(RES, "xml/watch_face_info.xml"));
        assertTrue("<Editable value=\"true\"/> 가 있어야 꾸미기에서 색을 고를 수 있다",
                info.contains("<Editable value=\"true\"/>"));
        String strings = read(new File(RES, "values/strings.xml"));
        for (String key : new String[]{"config_time_color", "config_time_color_crayon",
                "config_time_color_white"}) {
            assertTrue("문자열 리소스가 없다: " + key, strings.contains("name=\"" + key + "\""));
        }
    }


    // ------------------------------------------------------------------
    // 2.2 — 모던 픽셀·파스텔 리디자인 (2.2.1 은 versionCode 9)
    // ------------------------------------------------------------------

    @Test
    public void timeIsTheBiggestThingAndDateIsClearlySmaller() throws Exception {
        Document doc = parse(WATCHFACE);
        // 시간 네 자리: 110px 상자
        for (String name : new String[]{"digit_h1", "digit_h2", "digit_m1", "digit_m2"}) {
            Element part = partByName(doc, name);
            assertNotNull(name, part);
            assertEquals(name + " 글자 상자 높이", "110", part.getAttribute("height"));
            Element font = (Element) children(part, "Text").get(0)
                    .getElementsByTagName("BitmapFont").item(0);
            assertNotNull(font);
            assertEquals(name + " 글자 크기", "110", font.getAttribute("size"));
        }
        // 콜론도 같은 상자
        assertEquals("110", partByName(doc, "colon").getAttribute("height"));

        // 날짜는 35px — 시간보다 확실히 작다
        String text = read(WATCHFACE);
        assertTrue("날짜는 34~36px 이어야 한다", text.contains("size=\"35\""));
        assertFalse("예전 43px 날짜가 남아 있다", text.contains("size=\"43\""));

        // AOD 시간도 110px 상자로 맞춘다
        Element clock = (Element) doc.getElementsByTagName("DigitalClock").item(0);
        Element timeText = (Element) clock.getElementsByTagName("TimeText").item(0);
        assertEquals("110", timeText.getAttribute("height"));
    }

    @Test
    public void spritesAreSmallEnoughToLeaveTheEdgeClear() throws Exception {
        // 84px 상자 · 궤도 바깥 끝 183px → 상자 모서리는 원(반지름 225)에 정확히 닿는다.
        // 모서리는 투명하므로 실제로 잘리지 않으며, **잉크**가 가장자리 2px 안쪽에 머무는지는
        // tools/wff_check.py 가 스프라이트마다 잉크 네모의 가장 먼 모서리로 확인한다.
        double half = 84 / 2.0;
        double margin = 225.0 - (183.0 + half);
        assertTrue("상자가 원형 가장자리를 넘는다: " + margin, margin >= 0.0);

        Document doc = parse(WATCHFACE);
        NodeList parts = doc.getElementsByTagName("PartAnimatedImage");
        for (int i = 0; i < parts.getLength(); i++) {
            Element part = (Element) parts.item(i);
            assertEquals("상자 폭", "84", part.getAttribute("width"));
            assertEquals("상자 높이", "84", part.getAttribute("height"));
            // x·y 는 상자 좌상단 — 225 - 42 = 183
            assertTrue(part.getAttribute("name") + " 기준 좌표", transform(part, "x").startsWith("183 + ("));
        }
    }

    @Test
    public void bottomInfoUsesSmallPixelIcons() throws Exception {
        // 해 · 배터리 · 발도장 — 16~24px 픽셀 아이콘이 drawable-nodpi 에 있고 XML 이 PartImage 로 쓴다
        File dir = new File(RES, "drawable-nodpi");
        String[][] expected = {
                {"icon_sun_v0.png", "22", "22"},
                {"icon_battery_v0.png", "24", "14"},
                {"icon_paw_v0.png", "22", "22"},
        };
        for (String[] icon : expected) {
            File file = new File(dir, icon[0]);
            assertTrue("아이콘 리소스가 없다: " + icon[0], file.isFile());
            assertEquals(icon[0] + " 파일 크기", Integer.parseInt(icon[1]), pngWidth(file));
            assertEquals(icon[0] + " 파일 높이", Integer.parseInt(icon[2]), pngHeight(file));
            assertTrue("아이콘은 16~24px 이어야 한다", pngWidth(file) >= 16 && pngWidth(file) <= 24);
        }
        Document doc = parse(WATCHFACE);
        String[] refs = {"icon_sun_v0", "icon_battery_v0", "icon_paw_v0"};
        List<String> used = new ArrayList<>();
        NodeList images = doc.getElementsByTagName("Image");
        for (int i = 0; i < images.getLength(); i++) {
            used.add(((Element) images.item(i)).getAttribute("resource"));
        }
        for (String ref : refs) {
            assertTrue("watchface.xml 이 쓰지 않는다: " + ref, used.contains(ref));
        }
    }

    @Test
    public void crayonPaletteIsSoftPastel() throws Exception {
        Document doc = parse(WATCHFACE);
        Element config = (Element) doc.getElementsByTagName("ColorConfiguration").item(0);
        Element crayon = children(config, "ColorOption").get(0);
        String[] colors = crayon.getAttribute("colors").trim().split("\\s+");
        assertEquals("자리 다섯 개", 5, colors.length);
        Set<String> distinct = new TreeSet<>(java.util.Arrays.asList(colors));
        assertEquals("다섯 자리가 서로 다른 파스텔", 5, distinct.size());
        for (String c : colors) {
            int r = Integer.parseInt(c.substring(3, 5), 16);
            int g = Integer.parseInt(c.substring(5, 7), 16);
            int b = Integer.parseInt(c.substring(7, 9), 16);
            int max = Math.max(r, Math.max(g, b));
            int min = Math.min(r, Math.min(g, b));
            assertTrue("너무 어둡다: " + c, max >= 150);
            assertTrue("형광기(채도)가 강하다: " + c, max - min <= 140);
        }
    }

    @Test
    public void bottomInfoIsInTwoCentredRows() throws Exception {
        // 해+온도, 배터리+잔량이 한 줄, 발도장+걸음수가 그 아래 한 줄 — 모두 가운데(225) 기준
        Document doc = parse(WATCHFACE);
        List<Element> texts = new ArrayList<>();
        NodeList all = doc.getElementsByTagName("PartText");
        for (int i = 0; i < all.getLength(); i++) {
            Element el = (Element) all.item(i);
            if ("26".equals(el.getAttribute("height"))) {
                texts.add(el);
            }
        }
        assertTrue("하단 정보 글자(26px)가 셋 이상이어야 한다", texts.size() >= 3);
        for (Element el : texts) {
            String template = el.getTextContent();
            assertTrue("하단 정보는 아이콘 옆 숫자여야 한다: " + template,
                    template.contains("%s") && (template.contains("°") || template.contains("%")));
        }
    }

    @Test
    public void everyClockTextGetsADarkOutlineForTheBrightGrass() throws Exception {
        // 잔디 배경은 밝은 연두 풀밭이라 흰·파스텔 글자가 묻히기 쉽다.
        // 시간·날짜·하단 정보마다 같은 것을 진초록(#99103312)으로 네 방향에 깔아 테두리로 쓴다.
        Document doc = parse(WATCHFACE);
        String ink = "#99103312";

        // 오전/오후 배지만 작은 글씨라 조금 더 진한 진초록(#e6103312)을 쓴다 — 같은 계열의 테두리
        String ampmInk = "#e6103312";

        // 시간·오전오후 — 자리 모두 shadow0..3 파트가 본 글자와 같은 tint 로 있어야 한다
        for (String slot : new String[]{"digit_h1", "digit_h2", "colon", "digit_m1", "digit_m2",
                "ampm"}) {
            Element main = partByName(doc, slot);
            assertNotNull("시간 파트가 없다: " + slot, main);
            String want = "ampm".equals(slot) ? ampmInk : ink;
            for (int i = 0; i < 4; i++) {
                Element shadow = partByName(doc, "shadow" + i + "_" + slot);
                assertNotNull("테두리 파트가 없다: shadow" + i + "_" + slot, shadow);
                assertEquals("테두리는 진초록: " + slot, want, shadow.getAttribute("tintColor"));
                assertEquals("테두리는 본 글자와 같은 상자: " + slot,
                        main.getAttribute("height"), shadow.getAttribute("height"));
            }
            assertNotEquals("본 글자는 테두리 색이 아니다: " + slot,
                    ink, main.getAttribute("tintColor"));
        }

        // 날짜 — 일~토 일곱 갈래마다 테두리 4 + 본 글자 1
        int branches = 0;
        NodeList conditions = doc.getElementsByTagName("Condition");
        for (int i = 0; i < conditions.getLength(); i++) {
            for (Element compare : children((Element) conditions.item(i), "Compare")) {
                if (!compare.getAttribute("expression").startsWith("wd_")) {
                    continue;
                }
                branches++;
                List<Element> texts = children(compare, "PartText");
                int shadows = 0;
                for (Element text : texts) {
                    Element font = (Element) text.getElementsByTagName("BitmapFont").item(0);
                    if (font != null && ink.equals(font.getAttribute("color"))) {
                        shadows++;
                    }
                }
                assertEquals("날짜 갈래마다 테두리 네 방향", 4, shadows);
                assertEquals("날짜 갈래마다 본 글자 하나", 5, texts.size());
            }
        }
        assertEquals("날짜는 일~토 일곱 갈래", 7, branches);

        // 하단 정보(26px) — 글자마다 테두리 네 방향
        int outlined = 0;
        NodeList all = doc.getElementsByTagName("PartText");
        for (int i = 0; i < all.getLength(); i++) {
            Element el = (Element) all.item(i);
            if ("26".equals(el.getAttribute("height"))) {
                Element font = (Element) el.getElementsByTagName("BitmapFont").item(0);
                if (font != null && ink.equals(font.getAttribute("color"))) {
                    outlined++;
                }
            }
        }
        assertTrue("하단 정보 테두리가 모자란다: " + outlined, outlined >= 12);
    }

    // ---------------------------------------------------------------- 도우미

    @Test
    public void twelveHourIsTheDefaultAndDropsTheLeadingZero() throws Exception {
        // 2.2.2 — 기본은 12시간제(앞자리 0 생략). 꾸미기에서 24시간제를 켤 수 있다.
        Document doc = parse(WATCHFACE);
        Element hour24 = booleanConfig(doc, "hour24");
        assertNotNull("BooleanConfiguration hour24 가 없다", hour24);
        assertEquals("@string/config_hour_24", hour24.getAttribute("displayName"));
        assertEquals("기본값은 12시간제(꺼짐)", "FALSE",
                hour24.getAttribute("defaultValue").toUpperCase(java.util.Locale.ROOT));

        // 시 자리는 [HOUR_1_12] 를 쓰고, 십의 자리 폭이 0 이 될 수 있어야 가운데 정렬이 맞는다
        String text = read(WATCHFACE).replaceAll("(?s)<!--.*?-->", "");
        assertTrue("12시간제 시 자리에 [HOUR_1_12] 가 없다", text.contains("[HOUR_1_12]"));
        assertTrue("24시간제 시 자리에 [HOUR_0_23] 이 없다", text.contains("[HOUR_0_23]"));

        Element tens = partByName(doc, "digit_h1");
        // 시 십의 자리 폭은 다른 자리들의 x 식 안에 들어간다 — 12시간제 1~9시에는 0 이다
        String centers = transform(partByName(doc, "digit_h2"), "x");
        assertTrue("시 십의 자리 폭이 12시간제 1~9시에 0 이어야 한다: " + centers,
                centers.contains("[HOUR_1_12] >= 10 ? 26.1 : 0"));
        // 1~9시에는 십의 자리를 감춘다 (alpha 는 0~255 단위)
        String alpha = transform(tens, "alpha");
        assertTrue("십의 자리 알파 식: " + alpha,
                alpha.contains("[HOUR_1_12] >= 10 ? 255 : 0"));

        // 그림자도 같은 식을 써서 함께 사라져야 한다
        for (int i = 0; i < 4; i++) {
            Element shadow = partByName(doc, "shadow" + i + "_digit_h1");
            assertNotNull("테두리 파트가 없다: shadow" + i + "_digit_h1", shadow);
            assertEquals("테두리도 같은 알파 식을 쓴다", alpha, transform(shadow, "alpha"));
        }
    }

    @Test
    public void ampmBadgeSitsRightOfTheTimeAndHidesIn24Hour() throws Exception {
        // `8:32 PM` — 시간 오른쪽 위에 작은 AM/PM. 24시간제에서는 alpha 0 으로 숨는다.
        Document doc = parse(WATCHFACE);
        Element ampm = partByName(doc, "ampm");
        assertNotNull("ampm 파트가 없다", ampm);
        assertEquals("PartText", ampm.getTagName());
        NodeList params = ampm.getElementsByTagName("Parameter");
        assertEquals("문자열 파라미터 하나", 1, params.getLength());
        assertEquals("오전/오후는 [AMPM_STRING] 을 쓴다", "[AMPM_STRING]",
                ((Element) params.item(0)).getAttribute("expression"));
        assertTrue("글자 자리(%s)가 있어야 한다", ampm.getTextContent().contains("%s"));
        String x = transform(ampm, "x");
        assertTrue("시간 오른쪽 끝에서 시작해야 한다: " + x,
                x.startsWith("(225 + (") && x.contains(") / 2 + "));
        assertEquals("24시간제에서는 숨긴다", "([CONFIGURATION.hour24] == \"TRUE\" ? 0 : 255)",
                transform(ampm, "alpha"));
        for (int i = 0; i < 4; i++) {
            Element shadow = partByName(doc, "shadow" + i + "_ampm");
            assertNotNull("오전/오후 테두리 파트가 없다: shadow" + i + "_ampm", shadow);
            assertEquals("테두리는 진한 진초록", "#e6103312", shadow.getAttribute("tintColor"));
            assertTrue("테두리도 본 글자와 같은 자리: " + transform(shadow, "x"),
                    transform(shadow, "x").startsWith(x));
        }

        // 크레파스 폰트에 A · M · P 글리프가 들어 있어야 그려진다
        for (String letter : new String[]{"A", "M", "P"}) {
            Element ch = character(doc, letter);
            assertNotNull("BitmapFont 에 글자가 없다: " + letter, ch);
            assertTrue("글리프 리소스", ch.getAttribute("resource").startsWith("glyph_"));
            assertTrue("알파벳 PNG 가 없다: " + ch.getAttribute("resource"),
                    new File(RES, "drawable-nodpi/" + ch.getAttribute("resource") + ".png").isFile());
        }
    }

    @Test
    public void hourFormatToggleIsTranslated() throws Exception {
        // 꾸미기 '24시간제' — 기기 언어에 따라 이름이 다르고, 두 파일 모두 있어야 편집 화면에 뜬다.
        String ko = read(new File(RES, "values/strings.xml"));
        String en = read(new File(RES, "values-en/strings.xml"));
        assertTrue("한글 이름", ko.contains("<string name=\"config_hour_24\">24시간제</string>"));
        assertTrue("영문 이름", en.contains("<string name=\"config_hour_24\">24-hour format</string>"));
        assertTrue("꾸미기가 켜져 있어야 토글이 보인다",
                read(new File(RES, "xml/watch_face_info.xml")).contains("<Editable value=\"true\"/>"));
    }

    @Test
    public void grassBackgroundIsOffByDefaultAndTogglesInTheEditor() throws Exception {
        // 꾸미기 '잔디 배경' — BooleanConfiguration grassBg(기본 FALSE).
        // 켜면 450×450 도트 연두 풀밭(bg_grass_v0)이 다이얼 위에 깔리고, AOD 에서는 늘 숨김.
        Document doc = parse(WATCHFACE);
        Element config = booleanConfig(doc, "grassBg");
        assertNotNull("BooleanConfiguration grassBg 가 없다", config);
        assertEquals("@string/config_grass_bg", config.getAttribute("displayName"));
        assertEquals("기본값은 꺼짐", "FALSE",
                config.getAttribute("defaultValue").toUpperCase(java.util.Locale.ROOT));

        Element grass = group(doc, "grass_bg_layer");
        assertNotNull("grass_bg_layer 묶음이 있어야 한다", grass);
        List<Element> variants = children(grass, "Variant");
        assertEquals(1, variants.size());
        assertEquals("AMBIENT", variants.get(0).getAttribute("mode"));
        assertEquals("alpha", variants.get(0).getAttribute("target"));
        assertEquals("AOD 에서는 언제나 숨김", "0", variants.get(0).getAttribute("value"));

        // 켜짐 조건 — WFF 표준으로 BooleanConfiguration 은 "TRUE"/"FALSE" 문자열과 비교한다
        Element condition = children(grass, "Condition").get(0);
        String expression = children(children(condition, "Expressions").get(0), "Expression")
                .get(0).getTextContent().trim();
        assertTrue("조건식: " + expression,
                expression.contains("[CONFIGURATION.grassBg]") && expression.contains("== \"TRUE\""));

        List<Element> parts = children(children(condition, "Compare").get(0), "PartImage");
        assertEquals("켜짐일 때 까는 것은 PartImage 하나", 1, parts.size());
        Element image = parts.get(0);
        assertEquals("450", image.getAttribute("width"));
        assertEquals("450", image.getAttribute("height"));
        assertEquals("bg_grass_v0", children(image, "Image").get(0).getAttribute("resource"));

        File bg = new File(RES, "drawable-nodpi/bg_grass_v0.png");
        assertTrue("배경 그림이 없다: bg_grass_v0.png", bg.isFile());
        assertEquals("배경은 450×450", 450, pngWidth(bg));
        assertEquals("배경은 450×450", 450, pngHeight(bg));

        // 다이얼(맨 뒤) → 잔디 → 포켓몬 → 날짜·정보 → 시간 순서여야 글자가 가려지지 않는다
        assertTrue("잔디는 포켓몬 무대보다 먼저(뒤)에 그려져야 한다",
                groupIndex(doc, "grass_bg_layer") < groupIndex(doc, "pokemon_stage"));
        assertTrue("잔디는 시간 묶음보다 먼저(뒤)에 그려져야 한다",
                groupIndex(doc, "grass_bg_layer") < groupIndex(doc, "time_layer"));

        String strings = read(new File(RES, "values/strings.xml"));
        assertTrue("문자열 리소스가 없다: config_grass_bg", strings.contains("name=\"config_grass_bg\""));
    }


    private static int pngWidth(File file) {
        return pngSize(file)[0];
    }

    private static int pngHeight(File file) {
        return pngSize(file)[1];
    }

    /** PNG IHDR 의 폭·높이 (바이트 16~23). 자바 ImageIO 없이 읽는다. */
    private static int[] pngSize(File file) {
        try (java.io.InputStream in = new java.io.FileInputStream(file)) {
            byte[] head = in.readNBytes(24);
            java.nio.ByteBuffer buf = java.nio.ByteBuffer.wrap(head)
                    .order(java.nio.ByteOrder.BIG_ENDIAN);
            return new int[]{buf.getInt(16), buf.getInt(20)};
        } catch (Exception e) {
            throw new IllegalStateException(file.getName(), e);
        }
    }

    private static Element booleanConfig(Document doc, String id) {
        NodeList list = doc.getElementsByTagName("BooleanConfiguration");
        for (int i = 0; i < list.getLength(); i++) {
            Element el = (Element) list.item(i);
            if (id.equals(el.getAttribute("id"))) {
                return el;
            }
        }
        return null;
    }

    private static Element character(Document doc, String name) {
        NodeList list = doc.getElementsByTagName("Character");
        for (int i = 0; i < list.getLength(); i++) {
            Element el = (Element) list.item(i);
            if (name.equals(el.getAttribute("name"))) {
                return el;
            }
        }
        return null;
    }

    private static Element group(Document doc, String name) {
        NodeList groups = doc.getElementsByTagName("Group");
        for (int i = 0; i < groups.getLength(); i++) {
            Element el = (Element) groups.item(i);
            if (name.equals(el.getAttribute("name"))) {
                return el;
            }
        }
        return null;
    }

    /** XML 문서 순서(먼저 선언 = 뒤에 그려짐)에서 묶음의 위치. */
    private static int groupIndex(Document doc, String name) {
        NodeList groups = doc.getElementsByTagName("Group");
        for (int i = 0; i < groups.getLength(); i++) {
            Element el = (Element) groups.item(i);
            if (name.equals(el.getAttribute("name"))) {
                return i;
            }
        }
        return -1;
    }

    private static Element partByName(Document doc, String name) {
        NodeList all = doc.getElementsByTagNameNS("*", "*");
        for (int i = 0; i < all.getLength(); i++) {
            Element el = (Element) all.item(i);
            if (name.equals(el.getAttribute("name"))) {
                return el;
            }
        }
        return null;
    }

    private static List<Element> children(Element parent, String tag) {
        List<Element> out = new ArrayList<>();
        if (parent == null) {
            return out;
        }
        NodeList nodes = parent.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            if (nodes.item(i) instanceof Element && tag.equals(nodes.item(i).getNodeName())) {
                out.add((Element) nodes.item(i));
            }
        }
        return out;
    }

    private static List<Element> iterable(NodeList nodes) {
        List<Element> out = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            out.add((Element) nodes.item(i));
        }
        return out;
    }

    private static String transform(Element part, String target) {
        for (Element transform : children(part, "Transform")) {
            if (target.equals(transform.getAttribute("target"))) {
                return transform.getAttribute("value");
            }
        }
        return "";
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
