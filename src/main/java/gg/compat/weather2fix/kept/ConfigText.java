package gg.compat.weather2fix.kept;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A settings file as text plus the place of every value in it, so that single values can be exchanged while the
 * comments, the order and everything else stay as they are. Knows TOML, JSON (with comments) and "key = value" files
 * with or without [sections]. A key that is in the file more than once, or in a list of tables, is left out.
 */
final class ConfigText {
  enum Kind { TOML, JSON, LINES }

  final String text;
  final Kind kind;
  /** Path of a value ("table.key") -> where its text starts and ends. */
  private final Map<String, int[]> spans = new LinkedHashMap<>();
  private final Set<String> twice = new HashSet<>();
  /** Is there content that is neither a comment, a section nor a value (a plain list of names, for example)? */
  private boolean loose;
  /** Are there parts that keys() leaves out (a list of tables, a key that is there more than once)? */
  private boolean hidden;
  /** What stands in those parts, without spaces and comments. */
  private final StringBuilder hiddenText = new StringBuilder();

  private ConfigText(String text, Kind kind) {
    this.text = text;
    this.kind = kind;
  }

  /** Reads a file's text; null when it cannot be understood. */
  static ConfigText parse(String name, String text) {
    String n = name.toLowerCase(Locale.ROOT);
    Kind kind = n.endsWith(".toml") ? Kind.TOML : n.endsWith(".json") || n.endsWith(".json5") ? Kind.JSON : Kind.LINES;
    ConfigText t = new ConfigText(text, kind);
    try {
      if (kind == Kind.JSON) {
        if (!new Json(t).read()) return null;
      } else {
        t.readLines(kind == Kind.TOML);
      }
    } catch (RuntimeException e) {
      return null;
    }
    for (String k : new java.util.TreeSet<>(t.twice)) t.hiddenText.append(k).append('=').append(essence(t.raw(k), kind));
    for (String k : t.twice) t.spans.remove(k);
    if (!t.twice.isEmpty()) t.hidden = true;
    if (kind == Kind.LINES && !t.twice.isEmpty()) t.loose = true; // a list of entries rather than settings
    return t;
  }

  /** Can every line be exchanged value by value? */
  boolean structured() {
    return !loose;
  }

  boolean hidden() {
    return hidden;
  }

  String hiddenText() {
    return hiddenText.toString();
  }

  /** The text without comment lines and spaces: the same for two files that differ in their looks only. */
  static String essence(String text, Kind kind) {
    StringBuilder sb = new StringBuilder(text.length());
    for (String line : text.split("\n")) {
      String s = line.strip();
      if (kind == Kind.JSON ? s.startsWith("//") : s.startsWith("#") || kind == Kind.LINES && (s.startsWith("!") || s.startsWith(";") || s.startsWith("//"))) continue;
      for (int i = 0; i < s.length(); i++) if (!Character.isWhitespace(s.charAt(i)) && s.charAt(i) != '\uFEFF') sb.append(s.charAt(i));
    }
    return sb.toString();
  }

  Set<String> keys() {
    return spans.keySet();
  }

  /** The value as it stands in the file (quotes kept), or null. */
  String raw(String key) {
    int[] s = spans.get(key);
    return s == null ? null : text.substring(s[0], s[1]);
  }

  /** The value without its quotes, or null. */
  String value(String key) {
    String r = raw(key);
    return r == null ? null : unquote(r);
  }

  /** The text with some values exchanged. */
  String with(Map<String, String> newRaw) {
    List<Map.Entry<String, String>> todo = new ArrayList<>(newRaw.entrySet());
    todo.removeIf(e -> !spans.containsKey(e.getKey()));
    todo.sort((a, b) -> Integer.compare(spans.get(b.getKey())[0], spans.get(a.getKey())[0]));
    StringBuilder sb = new StringBuilder(text);
    for (Map.Entry<String, String> e : todo) {
      int[] s = spans.get(e.getKey());
      sb.replace(s[0], s[1], e.getValue());
    }
    return sb.toString();
  }

  /** The text without the whole lines of these keys (only for "key = value" files). */
  String withoutLines(Set<String> keys) {
    StringBuilder sb = new StringBuilder(text);
    List<int[]> at = new ArrayList<>();
    for (String k : keys) if (spans.containsKey(k)) at.add(spans.get(k));
    at.sort((a, b) -> Integer.compare(b[0], a[0]));
    for (int[] s : at) {
      int from = text.lastIndexOf('\n', Math.max(0, s[0] - 1)) + 1;
      int to = text.indexOf('\n', s[1]);
      sb.delete(from, to < 0 ? text.length() : to + 1);
    }
    return sb.toString();
  }

  private void put(String key, int from, int to) {
    if (spans.put(key, new int[]{from, to}) != null) twice.add(key);
  }

  static String unquote(String s) {
    return s.length() >= 2 && (s.charAt(0) == '"' || s.charAt(0) == '\'') && s.charAt(s.length() - 1) == s.charAt(0)
        ? s.substring(1, s.length() - 1) : s;
  }

  /** What sort of value this is; a value is only ever replaced by one of the same sort. */
  static char sort(String raw) {
    if (raw.isEmpty()) return 'e';
    char c = raw.charAt(0);
    if (c == '"' || c == '\'') return 's';
    if (c == '[') return 'l';
    if (c == '{') return 't';
    if (raw.equals("true") || raw.equals("false")) return 'b';
    if (raw.matches("[-+]?\\d[\\d_]*")) return 'i';
    if (raw.matches("[-+]?(\\d[\\d_]*\\.?\\d*|\\.\\d+)([eE][-+]?\\d+)?")) return 'd';
    return 'w';
  }

  // ------------------------------------------------------------------ TOML and "key = value"

  private void readLines(boolean toml) {
    String table = "";
    boolean listOfTables = false;
    int pos = 0;
    int len = text.length();
    while (pos < len) {
      int eol = text.indexOf('\n', pos);
      int end = eol < 0 ? len : eol;
      int next = eol < 0 ? len : eol + 1;
      int a = pos;
      int b = end;
      while (a < b && (Character.isWhitespace(text.charAt(a)) || text.charAt(a) == '﻿')) a++;
      while (b > a && Character.isWhitespace(text.charAt(b - 1))) b--;
      pos = next;
      if (a == b) continue;
      char c = text.charAt(a);
      if (c == '#' || !toml && (c == '!' || c == ';' || text.startsWith("//", a))) continue;
      if (c == '[') {
        int close = text.indexOf(']', a);
        if (close > 0 && close < b) {
          listOfTables = toml && text.startsWith("[[", a);
          if (listOfTables) hidden = true;
          table = tableName(text.substring(a + (listOfTables ? 2 : 1), close), toml);
          if (listOfTables) hiddenText.append("[[").append(table).append("]]");
          continue;
        }
        loose = true;
        continue;
      }
      int sep = separator(a, b, toml);
      if (sep < 0) {
        loose = true;
        continue;
      }
      int keyEnd = sep;
      while (keyEnd > a && Character.isWhitespace(text.charAt(keyEnd - 1))) keyEnd--;
      String key = text.substring(a, keyEnd);
      if (toml) key = unquote(key);
      int v = sep + 1;
      while (v < b && (text.charAt(v) == ' ' || text.charAt(v) == '\t')) v++;
      int vEnd = b;
      if (toml) {
        vEnd = tomlEnd(v, len);
        if (vEnd > end) { // a list over several lines
          int e2 = text.indexOf('\n', vEnd);
          pos = e2 < 0 ? len : e2 + 1;
        }
      }
      if (listOfTables) hiddenText.append(key).append('=').append(essence(text.substring(v, Math.max(v, vEnd)), kind));
      else put(table.isEmpty() ? key : table + "." + key, v, Math.max(v, vEnd));
    }
  }

  private static String tableName(String raw, boolean toml) {
    if (!toml) return raw.trim();
    StringBuilder sb = new StringBuilder();
    boolean quoted = false;
    for (int i = 0; i < raw.length(); i++) {
      char c = raw.charAt(i);
      if (c == '"' || c == '\'') quoted = !quoted;
      else if (quoted || !Character.isWhitespace(c)) sb.append(c);
    }
    return sb.toString();
  }

  /** The = after the key ("mod:thing = 1" has its colon inside the key); in files that are not TOML also a colon. */
  private int separator(int a, int b, boolean toml) {
    if (toml && (text.charAt(a) == '"' || text.charAt(a) == '\'')) {
      int q = text.indexOf(text.charAt(a), a + 1);
      if (q < 0 || q >= b) return -1;
      int e = text.indexOf('=', q);
      return e < 0 || e >= b ? -1 : e;
    }
    int e = text.indexOf('=', a);
    if (e > a && e < b) return e;
    if (toml || e == a) return -1;
    int colon = text.indexOf(':', a);
    return colon > a && colon < b ? colon : -1;
  }

  /** Where a TOML value ends: after its closing quote or bracket, or before a comment or the end of the line. */
  private int tomlEnd(int v, int len) {
    if (v >= len) return v;
    char c = text.charAt(v);
    if (c == '"' || c == '\'') {
      String three = "" + c + c + c;
      if (text.startsWith(three, v)) {
        int e = text.indexOf(three, v + 3);
        return e < 0 ? len : e + 3;
      }
      return stringEnd(v, len);
    }
    if (c == '[' || c == '{') {
      int depth = 0;
      for (int i = v; i < len; i++) {
        char d = text.charAt(i);
        if (d == '"' || d == '\'') i = stringEnd(i, len) - 1;
        else if (d == '#') { int e = text.indexOf('\n', i); i = e < 0 ? len : e; }
        else if (d == '[' || d == '{') depth++;
        else if ((d == ']' || d == '}') && --depth == 0) return i + 1;
      }
      throw new IllegalStateException("open list");
    }
    int e = v;
    while (e < len && text.charAt(e) != '\n' && text.charAt(e) != '#') e++;
    while (e > v && Character.isWhitespace(text.charAt(e - 1))) e--;
    return e;
  }

  private int stringEnd(int v, int len) {
    char q = text.charAt(v);
    for (int i = v + 1; i < len; i++) {
      char c = text.charAt(i);
      if (c == '\n') break;
      if (c == '\\' && q == '"') i++;
      else if (c == q) return i + 1;
    }
    throw new IllegalStateException("open text");
  }

  // ------------------------------------------------------------------ JSON

  private static final class Json {
    private final ConfigText out;
    private final String s;
    private int p;

    Json(ConfigText out) {
      this.out = out;
      this.s = out.text;
    }

    /** False when the file is not one object (a plain list, for example): then only the whole file can be kept. */
    boolean read() {
      skip();
      if (p >= s.length()) return false;
      if (s.charAt(p) != '{') {
        out.loose = true;
        return true;
      }
      object("", 0);
      skip();
      return p >= s.length();
    }

    private void skip() {
      while (p < s.length()) {
        char c = s.charAt(p);
        if (Character.isWhitespace(c) || c == '﻿') p++;
        else if (s.startsWith("//", p)) { int e = s.indexOf('\n', p); p = e < 0 ? s.length() : e + 1; }
        else if (s.startsWith("/*", p)) { int e = s.indexOf("*/", p + 2); p = e < 0 ? s.length() : e + 2; }
        else return;
      }
    }

    private char peek() {
      if (p >= s.length()) throw new IllegalStateException("file ends early");
      return s.charAt(p);
    }

    private void string() {
      char q = peek();
      p++;
      while (peek() != q) p += s.charAt(p) == '\\' ? 2 : 1;
      p++;
    }

    private void object(String prefix, int depth) {
      if (depth > 40) throw new IllegalStateException("too deep");
      p++;
      while (true) {
        skip();
        char c = peek();
        if (c == '}') { p++; return; }
        if (c == ',') { p++; continue; }
        int k = p;
        if (c == '"' || c == '\'') string();
        else while (peek() != ':' && !Character.isWhitespace(peek())) p++;
        String key = unquote(s.substring(k, p));
        skip();
        if (peek() != ':') throw new IllegalStateException("no value");
        p++;
        skip();
        String path = prefix + key;
        int v = p;
        if (peek() == '{') {
          object(path + ".", depth + 1);
        } else {
          value(depth);
          out.put(path, v, p);
        }
      }
    }

    private void value(int depth) {
      char c = peek();
      if (c == '"' || c == '\'') { string(); return; }
      if (c == '[' || c == '{') {
        int open = 0;
        while (true) {
          skip();
          char d = peek();
          if (d == '"' || d == '\'') { string(); continue; }
          p++;
          if (d == '[' || d == '{') open++;
          else if ((d == ']' || d == '}') && --open == 0) return;
        }
      }
      int from = p;
      while (p < s.length() && ",}]".indexOf(s.charAt(p)) < 0 && !Character.isWhitespace(s.charAt(p))) p++;
      if (p == from) throw new IllegalStateException("no value");
    }
  }
}
