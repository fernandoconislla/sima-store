package com.simastore.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import com.simastore.data.model.Game;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class CartStore {
    private static final String PREFS_NAME = "sima_cart";
    private static final String KEY_ITEMS = "cart_items_json";

    private final SharedPreferences prefs;

    public CartStore(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public List<Game> getItems() {
        List<Game> items = new ArrayList<>();
        String raw = prefs.getString(KEY_ITEMS, "[]");
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                items.add(new Game(
                        obj.getInt("id"),
                        obj.getString("title"),
                        obj.getDouble("price"),
                        obj.optString("currency", "USD"),
                        obj.optString("image", "")
                ));
            }
        } catch (JSONException ignored) {
        }
        return items;
    }

    public boolean contains(int gameId) {
        for (Game game : getItems()) {
            if (game.getId() == gameId) {
                return true;
            }
        }
        return false;
    }

    public boolean addItem(Game game) {
        List<Game> items = getItems();
        for (Game existing : items) {
            if (existing.getId() == game.getId()) {
                return false;
            }
        }
        items.add(game);
        saveItems(items);
        return true;
    }

    public void removeItem(int gameId) {
        List<Game> items = getItems();
        List<Game> updated = new ArrayList<>();
        for (Game game : items) {
            if (game.getId() != gameId) {
                updated.add(game);
            }
        }
        saveItems(updated);
    }

    public void clear() {
        prefs.edit().remove(KEY_ITEMS).apply();
    }

    public int getCount() {
        return getItems().size();
    }

    public double getTotal() {
        double total = 0.0;
        for (Game game : getItems()) {
            total += game.getPrice();
        }
        return total;
    }

    private void saveItems(List<Game> items) {
        JSONArray array = new JSONArray();
        for (Game game : items) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("id", game.getId());
                obj.put("title", game.getTitle());
                obj.put("price", game.getPrice());
                obj.put("currency", game.getCurrency());
                obj.put("image", game.getImage());
                array.put(obj);
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString(KEY_ITEMS, array.toString()).apply();
    }
}
