package fr.monbadge.android;

import java.util.Locale;
import java.util.UUID;

final class Badge {
    final String id, name, uid;
    final int color;
    Badge(String id, String name, String uid) {
        this(id,name,uid,0);
    }
    Badge(String id, String name, String uid,int color) {
        this.color = color>=0 && color<5 ? color : 0;
        this.id = UUID.fromString(id).toString();
        this.name = name.trim();
        if (this.name.isEmpty() || this.name.length() > 80 || this.name.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Choisis un nom de 1 à 80 caractères, sans retour à la ligne.");
        this.uid = normalize(uid);
    }
    static String normalize(String value) {
        String s = value.replaceAll("[ :\\-]", "").toUpperCase(Locale.ROOT);
        if (!(s.length() == 8 || s.length() == 14 || s.length() == 20) || !s.matches("[0-9A-F]+"))
            throw new IllegalArgumentException("L’identifiant doit contenir 8, 14 ou 20 caractères hexadécimaux (0–9, A–F).");
        return s;
    }
    static String hex(byte[] bytes) {
        StringBuilder text = new StringBuilder();
        for (byte b : bytes) text.append(String.format(Locale.ROOT, "%02X", b & 255));
        return text.toString();
    }
    String formatted() { return uid.replaceAll("(..)(?!$)", "$1 "); }
}
