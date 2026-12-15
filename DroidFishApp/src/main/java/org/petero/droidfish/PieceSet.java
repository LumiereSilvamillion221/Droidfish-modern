/*
    DroidFish - An Android chess program.
    Copyright (C) 2019  Peter Österlund, peterosterlund2@gmail.com

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package org.petero.droidfish;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import com.caverock.androidsvg.SVG;
import com.caverock.androidsvg.SVGParseException;

import org.petero.droidfish.gamelogic.Piece;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Handle rendering of chess pieces. */
public class PieceSet {
    private static PieceSet inst = null;

    private HashMap<String,Integer> nameToPieceType;
    private SVG[] svgTable = new SVG[Piece.nPieceTypes];
    private Bitmap[] bitmapTable = new Bitmap[Piece.nPieceTypes];
    private Set<String> availPieceSets;
    private String defaultPieceSet = "glass3d";
    private final HashMap<String,byte[]> glassPng = new HashMap<>();
    private String cachedPieceSet = defaultPieceSet;
    private int cachedSquareSize = -1;
    private int cachedWhiteColor = 0xffffffff;
    private int cachedBlackColor = 0xff000000;
    private boolean glassPieces = true;
    private int cachedGlowColor = 0;

    /** Get singleton instance. */
    public static PieceSet instance() {
        if (inst == null)
            inst = new PieceSet();
        return inst;
    }

    private PieceSet() {
        nameToPieceType = new HashMap<>();
        nameToPieceType.put("wk.svg", Piece.WKING);
        nameToPieceType.put("wq.svg", Piece.WQUEEN);
        nameToPieceType.put("wr.svg", Piece.WROOK);
        nameToPieceType.put("wb.svg", Piece.WBISHOP);
        nameToPieceType.put("wn.svg", Piece.WKNIGHT);
        nameToPieceType.put("wp.svg", Piece.WPAWN);
        nameToPieceType.put("bk.svg", Piece.BKING);
        nameToPieceType.put("bq.svg", Piece.BQUEEN);
        nameToPieceType.put("br.svg", Piece.BROOK);
        nameToPieceType.put("bb.svg", Piece.BBISHOP);
        nameToPieceType.put("bn.svg", Piece.BKNIGHT);
        nameToPieceType.put("bp.svg", Piece.BPAWN);

        String[] sa = {
                defaultPieceSet, "chesscases",
                "alfonso", "alpha", "cburnett", "chessicons", "chessmonk",
                "freestaunton", "kilfiger", "leipzig", "magnetic", "maya",
                "merida", "merida_new", "metaltops", "pirat", "regular",
                "wikimedia",
        };
        availPieceSets = new HashSet<>(Arrays.asList(sa));

        parseSvgData();
    }

    /** Re-parse SVG data if piece properties have changed. */
    final void readPrefs(SharedPreferences settings) {
        String pieceSet = settings.getString("viewPieceSet", cachedPieceSet);
        boolean modified = !pieceSet.equals(cachedPieceSet);
        if (modified) {
            cachedPieceSet = pieceSet;
            parseSvgData();
        }

        boolean glass = settings.getBoolean("viewPieceGlass", true);
        if (glass != glassPieces) {
            glassPieces = glass;
            modified = true;
        }

        ColorTheme ct = ColorTheme.instance();
        int whiteColor = ct.getColor(ColorTheme.BRIGHT_PIECE);
        int blackColor = ct.getColor(ColorTheme.DARK_PIECE);
        int glowColor = ct.getColor(ColorTheme.SELECTED_SQUARE);
        if (modified || whiteColor != cachedWhiteColor || blackColor != cachedBlackColor ||
            glowColor != cachedGlowColor) {
            cachedGlowColor = glowColor;
            recycleBitmaps();
            cachedWhiteColor = whiteColor;
            cachedBlackColor = blackColor;
            cachedSquareSize = -1;
        }
    }

    /** Return a bitmap for the specified piece type and square size. */
    public Bitmap getPieceBitmap(int pType, int sqSize) {
        if (sqSize != cachedSquareSize) {
            recycleBitmaps();
            createBitmaps(sqSize);
            cachedSquareSize = sqSize;
        }
        return bitmapTable[pType];
    }

    private boolean isGlass3D() {
        return "glass3d".equals(cachedPieceSet) && availPieceSets.contains(cachedPieceSet);
    }

    /** Load the pre-rendered 3D glass sprite layers (PNG) of the "glass3d" piece set. */
    private void parseGlassData() {
        glassPng.clear();
        try (ZipInputStream zis = getZipStream()) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (!entry.isDirectory()) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int len;
                    while ((len = zis.read(buf)) != -1)
                        bos.write(buf, 0, len);
                    glassPng.put(entry.getName(), bos.toByteArray());
                }
                zis.closeEntry();
            }
        } catch (IOException ex) {
            throw new RuntimeException("Cannot read chess pieces data", ex);
        }
    }

    private Bitmap decodeLayer(String name, int size) {
        byte[] data = glassPng.get(name);
        if (data == null)
            return null;
        Bitmap src = BitmapFactory.decodeByteArray(data, 0, data.length);
        if (src == null || src.getWidth() == size)
            return src;
        Bitmap sc = Bitmap.createScaledBitmap(src, size, size, true);
        if (sc != src)
            src.recycle();
        return sc;
    }

    /** Compose the layered 3D glass sprites (body, specular, rim, silhouette) using the theme colours. */
    private void createGlassBitmaps(int sqSize) {
        int neon = cachedGlowColor | 0xFF000000;
        float[] hsv = new float[3];
        Color.colorToHSV(neon, hsv);
        int haloAlpha = Math.min(255, 0x70 + Math.round(0x90 * hsv[1]));
        float nr = Color.red(neon), ng = Color.green(neon), nb = Color.blue(neon);

        for (Map.Entry<String,Integer> e : nameToPieceType.entrySet()) {
            String pre = e.getKey().substring(0, 2);
            int pType = e.getValue();
            Bitmap body = decodeLayer(pre + "_body.png", sqSize);
            Bitmap spec = decodeLayer(pre + "_spec.png", sqSize);
            Bitmap rim = decodeLayer(pre + "_rim.png", sqSize);
            Bitmap sil = decodeLayer(pre + "_sil.png", sqSize);
            if (body == null || spec == null || rim == null || sil == null) {
                for (Bitmap b : new Bitmap[]{body, spec, rim, sil})
                    if (b != null)
                        b.recycle();
                continue;
            }

            Bitmap out = Bitmap.createBitmap(sqSize, sqSize, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            int[] off = new int[2];

            // Cast shadow (down-right) and contact shadow under the base
            Paint blur = new Paint(Paint.ANTI_ALIAS_FLAG);
            blur.setMaskFilter(new BlurMaskFilter(Math.max(2f, sqSize * 0.025f), BlurMaskFilter.Blur.NORMAL));
            Bitmap shadow = sil.extractAlpha(blur, off);
            Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            shadowPaint.setColor(Color.BLACK);
            shadowPaint.setAlpha(0x80);
            c.drawBitmap(shadow, off[0] + sqSize * 0.03f, off[1] + sqSize * 0.035f, shadowPaint);
            shadow.recycle();
            Paint ovalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            ovalPaint.setColor(Color.BLACK);
            ovalPaint.setAlpha(0x70);
            ovalPaint.setMaskFilter(new BlurMaskFilter(Math.max(2f, sqSize * 0.02f), BlurMaskFilter.Blur.NORMAL));
            c.drawOval(new RectF(sqSize * 0.18f, sqSize * 0.85f, sqSize * 0.82f, sqSize * 0.91f), ovalPaint);

            // Neon halo around the piece
            Paint haloBlur = new Paint(Paint.ANTI_ALIAS_FLAG);
            haloBlur.setMaskFilter(new BlurMaskFilter(Math.max(3f, sqSize * 0.045f), BlurMaskFilter.Blur.NORMAL));
            Bitmap halo = sil.extractAlpha(haloBlur, off);
            Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            haloPaint.setColor(neon);
            haloPaint.setAlpha(haloAlpha);
            c.drawBitmap(halo, off[0], off[1], haloPaint);
            halo.recycle();

            // The glass lets the board show through: clear everything under the piece
            Paint dstOut = new Paint();
            dstOut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
            c.drawBitmap(sil, 0, 0, dstOut);

            // Tinted glass body
            ColorMatrix cm = new ColorMatrix();
            if (Piece.isWhite(pType)) {
                int col = cachedWhiteColor;
                float ta = (col >>> 24) / 255f;
                float mr = Color.red(col) / 255f * 1.55f;
                float mg = Color.green(col) / 255f * 1.55f;
                float mb = Color.blue(col) / 255f * 1.55f;
                float add = 0.10f * 255;
                cm.set(new float[] {
                        mr, 0 , 0 , 0, add + nr * 0.04f,
                        0 , mg, 0 , 0, add + ng * 0.04f,
                        0 , 0 , mb, 0, add + nb * 0.04f,
                        0 , 0 , 0 , ta, 0
                });
            } else {
                int col = cachedBlackColor;
                float ta = (col >>> 24) / 255f;
                float mr = Math.min(Color.red(col) / 255f * 3.5f, 1f);
                float mg = Math.min(Color.green(col) / 255f * 3.5f, 1f);
                float mb = Math.min(Color.blue(col) / 255f * 3.5f, 1f);
                cm.set(new float[] {
                        mr, 0 , 0 , 0, nr * 0.08f,
                        0 , mg, 0 , 0, ng * 0.08f,
                        0 , 0 , mb, 0, nb * 0.08f,
                        0 , 0 , 0 , ta, 0
                });
            }
            Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            bodyPaint.setColorFilter(new ColorMatrixColorFilter(cm));
            c.drawBitmap(body, 0, 0, bodyPaint);

            // Neon rim light on the outer edge
            Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            rimPaint.setColorFilter(new PorterDuffColorFilter(neon, PorterDuff.Mode.SRC_IN));
            rimPaint.setAlpha(0xD8);
            c.drawBitmap(rim, 0, 0, rimPaint);

            // Specular reflections of the studio lights, added on top
            Paint specPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            specPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
            specPaint.setAlpha(0xF2);
            c.drawBitmap(spec, 0, 0, specPaint);

            body.recycle();
            spec.recycle();
            rim.recycle();
            sil.recycle();
            bitmapTable[pType] = out;
        }
    }

    private void parseSvgData() {
        if (isGlass3D()) {
            parseGlassData();
            return;
        }
        try (ZipInputStream zis = getZipStream()) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (!entry.isDirectory()) {
                    String name = entry.getName();
                    Integer pType = nameToPieceType.get(name);
                    if (pType != null) {
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] buf = new byte[4096];
                        int len;
                        while ((len = zis.read(buf)) != -1)
                            bos.write(buf, 0, len);
                        buf = bos.toByteArray();
                        ByteArrayInputStream bis = new ByteArrayInputStream(buf);
                        try {
                            svgTable[pType] = SVG.getFromInputStream(bis);
                        } catch (SVGParseException ignore) {
                        }
                    }
                }
                zis.closeEntry();
            }
        } catch (IOException ex) {
            throw new RuntimeException("Cannot read chess pieces data", ex);
        }
    }

    private ZipInputStream getZipStream() throws IOException {
        String set = availPieceSets.contains(cachedPieceSet) ? cachedPieceSet
                                                             : defaultPieceSet;
        String name = "pieces/" + set + ".zip";
        Context ctx = DroidFishApp.getContext();
        AssetManager assets = ctx.getAssets();
        InputStream is = assets.open(name);
        return new ZipInputStream(is);
    }

    private void recycleBitmaps() {
        for (int i = 0; i < Piece.nPieceTypes; i++) {
            if (bitmapTable[i] != null) {
                bitmapTable[i].recycle();
                bitmapTable[i] = null;
            }
        }
    }

    /** Give a piece bitmap a glass look: sheen, specular highlight, rim light and a neon halo. */
    private Bitmap applyGlass(Bitmap src, int size) {
        // Shrink the piece slightly so the halo is not clipped at the square edge
        Bitmap piece = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas pc = new Canvas(piece);
        pc.scale(0.9f, 0.9f, size / 2f, size / 2f);
        pc.drawBitmap(src, 0, 0, null);
        src.recycle();

        int neon = cachedGlowColor | 0xFF000000;   // saturated accent colour of the theme
        float[] hsv = new float[3];
        Color.colorToHSV(neon, hsv);
        int haloAlpha = 0x60 + Math.round(0x80 * hsv[1]); // saturated colours glow harder

        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        int[] offset = new int[2];

        // Outer neon halo
        Paint blurPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        blurPaint.setMaskFilter(new BlurMaskFilter(Math.max(2f, size * 0.07f), BlurMaskFilter.Blur.NORMAL));
        Bitmap halo = piece.extractAlpha(blurPaint, offset);
        Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        haloPaint.setColor(neon);
        haloPaint.setAlpha(haloAlpha);
        c.drawBitmap(halo, offset[0], offset[1], haloPaint);
        halo.recycle();

        // The glass body lets the board show through, only a little halo bleeds in
        Paint dstOut = new Paint();
        dstOut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        c.drawBitmap(piece, 0, 0, dstOut);
        c.drawBitmap(piece, 0, 0, null);

        // Shading layer, clipped to the piece shape afterwards
        Bitmap shade = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas sc = new Canvas(shade);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, size * 0.10f, 0, size * 0.80f,
                                       0x70FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        sc.drawRect(0, 0, size, size, p);
        p.setShader(new RadialGradient(size * 0.36f, size * 0.30f, size * 0.30f,
                                       0x99FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        sc.drawRect(0, 0, size, size, p);
        int tint = (neon & 0x00FFFFFF) | 0x66000000;
        p.setShader(new LinearGradient(0, size * 0.55f, 0, size * 0.90f,
                                       tint & 0x00FFFFFF, tint, Shader.TileMode.CLAMP));
        sc.drawRect(0, 0, size, size, p);
        p.setShader(null);

        // Rim light along the inside edge
        Bitmap pieceAlpha = piece.extractAlpha();
        Paint rimBlur = new Paint(Paint.ANTI_ALIAS_FLAG);
        rimBlur.setMaskFilter(new BlurMaskFilter(Math.max(1.5f, size * 0.03f), BlurMaskFilter.Blur.INNER));
        Bitmap inner = piece.extractAlpha(rimBlur, offset);
        Bitmap rim = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas rc = new Canvas(rim);
        Paint white = new Paint();
        white.setColor(Color.WHITE);
        rc.drawBitmap(pieceAlpha, 0, 0, white);
        rc.drawBitmap(inner, offset[0], offset[1], dstOut);
        Paint rimPaint = new Paint();
        rimPaint.setAlpha(0xB0);
        sc.drawBitmap(rim, 0, 0, rimPaint);

        Paint dstIn = new Paint();
        dstIn.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        sc.drawBitmap(pieceAlpha, 0, 0, dstIn);
        c.drawBitmap(shade, 0, 0, null);

        inner.recycle();
        rim.recycle();
        pieceAlpha.recycle();
        shade.recycle();
        piece.recycle();
        return out;
    }

    private void createBitmaps(int sqSize) {
        if (isGlass3D()) {
            createGlassBitmaps(sqSize);
            return;
        }
        Paint colorPaint = new Paint();
        {
            float[] f = new float[3];
            float[] o = new float[3];
            for (int i = 0; i < 3; i++) {
                int shift = 16 - i * 8;
                int w = (cachedWhiteColor >>> shift) & 0xff;
                int b = (cachedBlackColor >>> shift) & 0xff;
                o[i] = b;
                f[i] = (w - b) / (float)255;
            }
            float[] cm = new float[] {
                    f[0], 0   , 0   , 0   , o[0],
                    0   , f[1], 0   , 0   , o[1],
                    0   , 0   , f[2], 0   , o[2],
                    0   , 0   , 0   , 1   , 0
            };
            colorPaint.setColorFilter(new ColorMatrixColorFilter(cm));
        }

        Paint alphaPaint = null;
        int wAlpha = cachedWhiteColor >>> 24;
        int bAlpha = cachedBlackColor >>> 24;
        if (wAlpha != 0xff || bAlpha != 0xff) {
            float o = bAlpha;
            float k = (wAlpha - bAlpha) / (float)255;
            float kr = 0.299f, kg = 0.587f, kb = 0.114f;
            float[] cm = new float[] {
                    0   , 0   , 0   , 0   , 255,
                    0   , 0   , 0   , 0   , 255,
                    0   , 0   , 0   , 0   , 255,
                    kr*k, kg*k, kb*k, 0   , o
            };
            alphaPaint = new Paint();
            alphaPaint.setColorFilter(new ColorMatrixColorFilter(cm));
            alphaPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.MULTIPLY));
        }

        Bitmap svgBM = Bitmap.createBitmap(sqSize, sqSize, Bitmap.Config.ARGB_8888);
        Matrix scaleMat = new Matrix();

        for (int i = 0; i < Piece.nPieceTypes; i++) {
            SVG svg = svgTable[i];
            if (svg != null) {
                svgBM.eraseColor(Color.TRANSPARENT);
                Canvas canvas = new Canvas(svgBM);
                canvas.drawPicture(svg.renderToPicture(), new Rect(0, 0, sqSize, sqSize));

                Bitmap bm = Bitmap.createBitmap(sqSize, sqSize, Bitmap.Config.ARGB_8888);
                canvas = new Canvas(bm);
                canvas.drawBitmap(svgBM, scaleMat, colorPaint);

                if (alphaPaint != null)
                    canvas.drawBitmap(svgBM, scaleMat, alphaPaint);

                bitmapTable[i] = glassPieces ? applyGlass(bm, sqSize) : bm;
            }
        }

        svgBM.recycle();
    }
}
