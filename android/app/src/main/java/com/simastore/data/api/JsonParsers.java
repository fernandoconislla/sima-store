package com.simastore.data.api;

import com.simastore.data.model.AuthToken;
import com.simastore.data.model.Game;
import com.simastore.data.model.GameDetail;
import com.simastore.data.model.LibraryItem;
import com.simastore.data.model.Order;
import com.simastore.data.model.OrderItem;
import com.simastore.data.model.User;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class JsonParsers {
    private JsonParsers() {
    }

    public static String buildRegisterJson(String name, String email, String password) throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("name", name);
        obj.put("email", email);
        obj.put("password", password);
        return obj.toString();
    }

    public static String buildLoginJson(String email, String password) throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("email", email);
        obj.put("password", password);
        return obj.toString();
    }

    public static String buildCreateOrderJson(List<Integer> gameIds) throws JSONException {
        JSONArray ids = new JSONArray();
        for (Integer id : gameIds) {
            ids.put(id);
        }
        JSONObject obj = new JSONObject();
        obj.put("game_ids", ids);
        return obj.toString();
    }

    public static AuthToken parseToken(String body) throws JSONException {
        JSONObject obj = new JSONObject(body);
        return new AuthToken(
                obj.getString("token"),
                obj.optString("token_type", "Bearer"),
                obj.optInt("expires_in", 86400)
        );
    }

    public static User parseUser(String body) throws JSONException {
        JSONObject obj = new JSONObject(body);
        return new User(
                obj.getInt("id"),
                obj.getString("name"),
                obj.getString("email"),
                obj.optString("phone", ""),
                obj.optString("billing_address", ""),
                obj.optString("date_of_birth", ""),
                obj.optString("last_login_ip", "")
        );
    }

    public static List<Game> parseGames(String body) throws JSONException {
        JSONArray array = new JSONArray(body);
        List<Game> games = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            JSONObject obj = array.getJSONObject(i);
            games.add(new Game(
                    obj.getInt("id"),
                    obj.getString("title"),
                    obj.getDouble("price"),
                    obj.optString("currency", "USD"),
                    obj.getString("image"),
                obj.optBoolean("purchased", false)
            ));
        }
        return games;
    }

    public static GameDetail parseGameDetail(String body) throws JSONException {
        JSONObject obj = new JSONObject(body);
        return new GameDetail(
                obj.getInt("id"),
                obj.getString("title"),
                obj.getDouble("price"),
                obj.optString("currency", "USD"),
                obj.getString("image"),
                obj.getString("description"),
                obj.getString("platform"),
                obj.optBoolean("purchased", false)
        );
    }

    public static Order parseOrder(String body) throws JSONException {
        return parseOrderObject(new JSONObject(body));
    }

    public static List<Order> parseOrders(String body) throws JSONException {
        JSONArray array = new JSONArray(body);
        List<Order> orders = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            orders.add(parseOrderObject(array.getJSONObject(i)));
        }
        return orders;
    }

    private static Order parseOrderObject(JSONObject obj) throws JSONException {
        JSONArray itemsArray = obj.getJSONArray("items");
        List<OrderItem> items = new ArrayList<>(itemsArray.length());
        for (int i = 0; i < itemsArray.length(); i++) {
            JSONObject itemObj = itemsArray.getJSONObject(i);
            items.add(new OrderItem(
                    itemObj.getInt("game_id"),
                    itemObj.getString("title"),
                    itemObj.getDouble("price")
            ));
        }
        return new Order(
                obj.getInt("id"),
                obj.getDouble("total"),
                obj.optString("currency", "USD"),
                obj.getString("created_at"),
                items
        );
    }

    public static List<LibraryItem> parseLibrary(String body) throws JSONException {
        JSONArray array = new JSONArray(body);
        List<LibraryItem> items = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            JSONObject obj = array.getJSONObject(i);
            items.add(new LibraryItem(
                    obj.getInt("game_id"),
                    obj.getString("title"),
                    obj.getString("platform"),
                    obj.getString("image"),
                    obj.getString("license_key"),
                    obj.getInt("order_id"),
                    obj.getString("purchased_at")
            ));
        }
        return items;
    }

    public static ApiException parseApiError(int statusCode, String body) {
        String errorCode = "http_" + statusCode;
        String message = "HTTP error " + statusCode;
        if (body != null && !body.trim().isEmpty()) {
            try {
                JSONObject obj = new JSONObject(body);
                if (obj.has("message")) {
                    errorCode = obj.optString("error", errorCode);
                    message = obj.optString("message", message);
                } else if (obj.has("detail")) {
                    JSONArray detail = obj.optJSONArray("detail");
                    if (detail != null && detail.length() > 0) {
                        JSONObject first = detail.optJSONObject(0);
                        if (first != null && first.has("msg")) {
                            message = first.optString("msg", message);
                        }
                    } else {
                        String detailText = obj.optString("detail", "");
                        if (!detailText.isEmpty()) {
                            message = detailText;
                        }
                    }
                }
            } catch (JSONException ignored) {
            }
        }
        return new ApiException(statusCode, errorCode, message, false);
    }
}
