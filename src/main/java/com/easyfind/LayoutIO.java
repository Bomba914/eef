package com.easyfind;

import net.fabricmc.loader.api.FabricLoader;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Wczytywanie/zapisywanie układów. Format .txt: '#' = bedrock, '.' = pusto. Format .png: ciemny, nieprzezroczysty piksel = bedrock. */
public final class LayoutIO {
    public static final int MAX = 64;

    public static Path dir() {
        Path d = FabricLoader.getInstance().getConfigDir().resolve("easyfind").resolve("layouts");
        try {
            Files.createDirectories(d);
        } catch (IOException ignored) {
        }
        return d;
    }

    public static List<String> list() {
        try (Stream<Path> s = Files.list(dir())) {
            return s.filter(Files::isRegularFile)
                .map(p -> p.getFileName().toString())
                .filter(LayoutIO::supported)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
        } catch (IOException e) {
            return new ArrayList<>();
        }
    }

    public static boolean supported(String fileName) {
        String l = fileName.toLowerCase(Locale.ROOT);
        return l.endsWith(".txt") || l.endsWith(".png");
    }

    /** @return siatka [y][x] */
    public static boolean[][] load(Path p) throws IOException {
        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
        return n.endsWith(".png") ? loadPng(p) : loadTxt(p);
    }

    private static boolean[][] loadTxt(Path p) throws IOException {
        List<String> lines = new ArrayList<>(Files.readAllLines(p));
        while (!lines.isEmpty() && lines.get(lines.size() - 1).isBlank()) lines.remove(lines.size() - 1);
        if (lines.isEmpty()) throw new IOException("pusty plik");
        int h = Math.min(lines.size(), MAX);
        int w = 1;
        for (int i = 0; i < h; i++) w = Math.max(w, lines.get(i).length());
        w = Math.min(w, MAX);
        boolean[][] g = new boolean[h][w];
        for (int y = 0; y < h; y++) {
            String line = lines.get(y);
            for (int x = 0; x < Math.min(line.length(), w); x++) {
                char c = line.charAt(x);
                g[y][x] = c == '#' || c == 'X' || c == 'x' || c == '1';
            }
        }
        return g;
    }

    private static boolean[][] loadPng(Path p) throws IOException {
        BufferedImage img = ImageIO.read(p.toFile());
        if (img == null) throw new IOException("to nie jest poprawny PNG");
        int w = Math.min(img.getWidth(), MAX);
        int h = Math.min(img.getHeight(), MAX);
        boolean[][] g = new boolean[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = img.getRGB(x, y);
                int a = argb >>> 24;
                int r = (argb >> 16) & 0xFF, gr = (argb >> 8) & 0xFF, b = argb & 0xFF;
                g[y][x] = a >= 128 && (r + gr + b) / 3 < 128;
            }
        }
        return g;
    }

    public static String save(String name, boolean[][] cells) throws IOException {
        String safe = name.trim().replaceAll("[^a-zA-Z0-9_\\-]", "_");
        if (safe.isEmpty()) throw new IOException("pusta nazwa");
        StringBuilder sb = new StringBuilder();
        for (boolean[] row : cells) {
            for (boolean c : row) sb.append(c ? '#' : '.');
            sb.append('\n');
        }
        Files.writeString(dir().resolve(safe + ".txt"), sb.toString());
        return safe;
    }
}
