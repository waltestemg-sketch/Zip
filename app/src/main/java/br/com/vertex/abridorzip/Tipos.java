package br.com.vertex.abridorzip;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

final class Tipos {
    private static final Set<String> IMG = new HashSet<>(Arrays.asList(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg"));
    private static final Set<String> VIDEO = new HashSet<>(Arrays.asList(
            "mp4", "mov", "m4v", "3gp", "3gpp", "mkv", "webm", "avi", "mpg", "mpeg", "ts"));
    private static final Set<String> AUDIO = new HashSet<>(Arrays.asList(
            "mp3", "m4a", "aac", "wav", "ogg", "oga", "opus", "flac", "amr"));
    private static final Set<String> TEXTO = new HashSet<>(Arrays.asList(
            "txt", "xml", "json", "csv", "log", "md", "srt", "vtt", "ini", "yml", "yaml",
            "css", "js", "java", "kt", "py", "sql", "vcf", "ics", "tsv", "cfg", "conf", "properties"));

    private Tipos() {
    }

    static String ext(String nome) {
        int i = nome.lastIndexOf('.');
        return i < 0 ? "" : nome.substring(i + 1).toLowerCase(Locale.ROOT);
    }

    static boolean imagem(File f) {
        return IMG.contains(ext(f.getName()));
    }

    static boolean video(File f) {
        return VIDEO.contains(ext(f.getName()));
    }

    static boolean audio(File f) {
        return AUDIO.contains(ext(f.getName()));
    }

    static boolean pdf(File f) {
        return ext(f.getName()).equals("pdf");
    }

    static boolean html(File f) {
        String e = ext(f.getName());
        return e.equals("html") || e.equals("htm") || e.equals("xhtml");
    }

    static boolean texto(File f) {
        return TEXTO.contains(ext(f.getName()));
    }

    static int categoria(File f) {
        if (f.isDirectory()) return 0;
        if (imagem(f)) return 1;
        if (video(f)) return 2;
        if (audio(f)) return 3;
        if (pdf(f)) return 4;
        if (html(f)) return 5;
        if (texto(f)) return 6;
        return 7;
    }

    static String emoji(File f) {
        if (f.isDirectory()) return "📁";
        if (imagem(f)) return "🖼";
        if (video(f)) return "🎬";
        if (audio(f)) return "🎵";
        if (pdf(f)) return "📕";
        if (html(f)) return "🌐";
        if (texto(f)) return "📄";
        return "📎";
    }
}
