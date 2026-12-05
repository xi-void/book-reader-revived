package com.github.axet.bookreader.app;

import org.geometerplus.zlibrary.core.util.ZLTTFInfoDetector;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.util.Collections;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class TTFAnalyzerTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void discoversWindowsOnlyFontAndRegistersItsRegularFamily() throws IOException {
        byte[] font = font(0x00010000,
                new Name(3, 1, 1, "IM FELL English"),
                new Name(3, 1, 2, "Regular"),
                new Name(3, 1, 4, "IM FELL English Roman"));
        File file = folder.newFile("IMFellEnglish-Regular.ttf");
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(font);
        }
        assertArrayEquals(new String[]{"IM FELL English Roman"}, new TTFManager.TTFAnalyzer().getNames(file));
        File[] faces = new ZLTTFInfoDetector().collectFonts(Collections.singletonList(file)).get("IM FELL English");
        assertArrayEquals(new File[]{file, null, null, null}, faces);
    }

    @Test
    public void preservesMacintoshNameWhenUnicodeIsAlsoPresent() {
        byte[] font = font(0x4f54544f,
                new Name(0, 3, 4, "Unicode name"), new Name(1, 0, 4, "Hammonia-Gotisch OT"));
        assertEquals("Hammonia-Gotisch OT", fullName(font));
    }

    @Test
    public void decodesUnicodeAndWindowsFullRepertoireNames() {
        assertEquals("Épreuve", fullName(font(0x00010000, new Name(0, 4, 4, "Épreuve"))));
        assertEquals("Épreuve", fullName(font(0x00010000, new Name(3, 10, 4, "Épreuve"))));
    }

    private static String fullName(byte[] font) {
        return new TTFManager.TTFAnalyzer().getNames(new ByteArrayInputStream(font))[0];
    }

    private static class Name {
        final int platform, encoding, id;
        final byte[] text;

        Name(int platform, int encoding, int id, String text) {
            this.platform = platform;
            this.encoding = encoding;
            this.id = id;
            this.text = text.getBytes(Charset.forName(platform == 1 ? "US-ASCII" : "UTF-16BE"));
        }
    }

    // One sfnt directory entry, followed by its name table. The last string ends at the table boundary.
    private static byte[] font(int signature, Name... names) {
        int tableOffset = 12 + 16;
        int storageOffset = 6 + 12 * names.length;
        int tableLength = storageOffset;
        for (Name name : names)
            tableLength += name.text.length;
        ByteBuffer data = ByteBuffer.allocate(tableOffset + tableLength);
        data.putInt(signature).putShort((short) 1).putShort((short) 16).putInt(0);
        data.putInt(0x6e616d65).putInt(0).putInt(tableOffset).putInt(tableLength);
        data.putShort((short) 0).putShort((short) names.length).putShort((short) storageOffset);
        int offset = 0;
        for (Name name : names) {
            data.putShort((short) name.platform).putShort((short) name.encoding);
            data.putShort((short) (name.platform == 3 ? 0x0409 : 0)).putShort((short) name.id);
            data.putShort((short) name.text.length).putShort((short) offset);
            offset += name.text.length;
        }
        for (Name name : names)
            data.put(name.text);
        return data.array();
    }
}
