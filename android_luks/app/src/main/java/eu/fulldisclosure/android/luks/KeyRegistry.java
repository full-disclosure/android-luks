package eu.fulldisclosure.android.luks;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Names and file locations of the LUKS keys. The default key keeps its original
// files (sample.key.*); additional keys are stored next to it as key_<uuid>.key.*
public class KeyRegistry
{
    public static class KeyEntry
    {
        public final String id;
        public final String name;
        public final String baseName;

        KeyEntry(String id, String name, String baseName)
        {
            this.id = id;
            this.name = name;
            this.baseName = baseName;
        }

        @Override
        public String toString() { return name; }
    }

    public static final KeyEntry DEFAULT = new KeyEntry("default", "Default", "sample.key");

    private final SharedPreferences prefs;
    private final FileHelpers fh;

    KeyRegistry(Context context, FileHelpers fh)
    {
        this.prefs = context.getSharedPreferences("luks_keys", Context.MODE_PRIVATE);
        this.fh = fh;
    }

    public List<KeyEntry> getKeys()
    {
        List<KeyEntry> keys = new ArrayList<>();
        if (fh.hasKey())
            keys.add(DEFAULT);

        JSONArray extra = readExtra();
        for (int i = 0; i < extra.length(); i++)
        {
            JSONObject o = extra.optJSONObject(i);
            if (o == null)
                continue;
            String id = o.optString("id");
            String name = o.optString("name");
            try
            {
                id = UUID.fromString(id).toString(); // ids are UUIDs, never arbitrary file names
            }
            catch (IllegalArgumentException e)
            {
                continue;
            }
            KeyEntry k = new KeyEntry(id, name, "key_" + id + ".key");
            if (fh.hasKey(k.baseName))
                keys.add(k);
        }
        return keys;
    }

    public boolean nameExists(String name)
    {
        for (KeyEntry k : getKeys())
            if (k.name.equalsIgnoreCase(name))
                return true;
        return DEFAULT.name.equalsIgnoreCase(name);
    }

    public KeyEntry newEntry(String name)
    {
        String id = UUID.randomUUID().toString();
        return new KeyEntry(id, name, "key_" + id + ".key");
    }

    public void add(KeyEntry k) throws JSONException
    {
        JSONArray extra = readExtra();
        extra.put(new JSONObject().put("id", k.id).put("name", k.name));
        prefs.edit().putString("extra_keys", extra.toString()).commit();
    }

    public String getLastUsedId()
    {
        return prefs.getString("last_used_key", DEFAULT.id);
    }

    public void setLastUsedId(String id)
    {
        // commit(), not apply(): the app exits right after a successful unlock
        prefs.edit().putString("last_used_key", id).commit();
    }

    private JSONArray readExtra()
    {
        try
        {
            return new JSONArray(prefs.getString("extra_keys", "[]"));
        }
        catch (JSONException e)
        {
            return new JSONArray();
        }
    }
}
