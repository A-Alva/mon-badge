package fr.monbadge.android;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;

/** Local encrypted storage. No network, external storage or backup access. */
final class Vault {
    private static final String ALIAS = "badge-local-v1";
    private static final int MAGIC = 0x424C3031, MAX_BYTES = 1024 * 1024;
    private final AtomicFile file;
    Vault(Context context) { file = new AtomicFile(new File(context.getFilesDir(), "badges.enc")); }
    private SecretKey key(boolean allowCreate) throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if (ks.containsAlias(ALIAS)) return (SecretKey) ks.getKey(ALIAS, null);
        if (!allowCreate) throw new IOException("Clé de stockage indisponible. Les données existantes sont conservées.");
        KeyGenerator gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build());
        return gen.generateKey();
    }
    synchronized List<Badge> read() throws Exception {
        byte[] raw;
        try (InputStream in = file.openRead()) { raw = in.readNBytes(MAX_BYTES + 1); }
        catch (FileNotFoundException missing) { return new ArrayList<>(); }
        if (raw.length > MAX_BYTES || raw.length < 32) throw new IOException("Stockage invalide. Rien n’a été modifié.");
        DataInputStream data = new DataInputStream(new ByteArrayInputStream(raw));
        if (data.readInt() != MAGIC) throw new IOException("Format de stockage inconnu.");
        byte[] iv = new byte[12]; data.readFully(iv);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(false), new GCMParameterSpec(128, iv));
        cipher.updateAAD("BadgeLocal-v1".getBytes(StandardCharsets.UTF_8));
        JSONArray json = new JSONArray(new String(cipher.doFinal(data.readAllBytes()), StandardCharsets.UTF_8));
        if (json.length() > 500) throw new IOException("Trop de badges.");
        List<Badge> badges = new ArrayList<>(); Set<String> ids = new HashSet<>();
        for (int i = 0; i < json.length(); i++) {
            JSONObject o = json.getJSONObject(i);
            Badge badge = new Badge(o.getString("id"), o.getString("name"), o.getString("uid"),o.optInt("color",0));
            if (!ids.add(badge.id)) throw new IOException("Identifiant interne en double.");
            badges.add(badge);
        }
        return badges;
    }
    synchronized void write(List<Badge> badges) throws Exception {
        if (badges.size() > 500) throw new IOException("Limite : 500 badges.");
        JSONArray json = new JSONArray();
        for (Badge b : badges) json.put(new JSONObject().put("id", b.id).put("name", b.name).put("uid", b.uid).put("color",b.color));
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key(true));
        cipher.updateAAD("BadgeLocal-v1".getBytes(StandardCharsets.UTF_8));
        byte[] encoded = cipher.doFinal(json.toString().getBytes(StandardCharsets.UTF_8));
        FileOutputStream out = null;
        try {
            out = file.startWrite(); DataOutputStream data = new DataOutputStream(out);
            data.writeInt(MAGIC); data.write(cipher.getIV()); data.write(encoded); data.flush(); file.finishWrite(out);
        } catch (Exception e) { if (out != null) file.failWrite(out); throw e; }
    }
}
