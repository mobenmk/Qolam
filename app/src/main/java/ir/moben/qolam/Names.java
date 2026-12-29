package ir.moben.qolam;

class Names {
  static String bones(String s) {
    String from = "بپتطثسصجچحهخدذزضظرژشفقغگکكلمن", to = "bpttsssjchhxdzzzzrj$fgggkklmn";
    StringBuilder b = new StringBuilder();
    s = s.toLowerCase().replace("sh","$").replace("ch","c").replace("kh","x").replace("gh","g").replace("q","g").replace("ph","f").replace("zh","j");
    for (char ch : s.toCharArray()) {
      int i = from.indexOf(ch);
      if (i >= 0) ch = to.charAt(i);
      else if (!((ch >= 'a' && ch <= 'z') || ch == '$')) continue;
      if ("aeiouyvw".indexOf(ch) >= 0) continue;
      if (b.length() == 0 || b.charAt(b.length()-1) != ch) b.append(ch);
    }
    if (b.length() > 1 && b.charAt(b.length()-1) == 'h') b.setLength(b.length()-1);
    return b.toString();
  }
  static int lev(String a, String b) {
    int[] d = new int[b.length()+1]; for (int j = 0; j <= b.length(); j++) d[j] = j;
    for (int i = 1; i <= a.length(); i++) { int prev = d[0]; d[0] = i;
      for (int j = 1; j <= b.length(); j++) { int t = d[j];
        d[j] = Math.min(Math.min(d[j]+1, d[j-1]+1), prev + (a.charAt(i-1) == b.charAt(j-1) ? 0 : 1)); prev = t; } }
    return d[b.length()];
  }
  static double like(String a, String b) { int m = Math.max(a.length(), b.length()); return m == 0 ? 0 : 1 - lev(a,b)/(double)m; }
  static boolean near(String a, String b) {
    if (a.length() < 3 || b.length() < 3 || Math.abs(a.length()-b.length()) > 1) return false;
    int i = 0; while (i < Math.min(a.length(), b.length()) && a.charAt(i) == b.charAt(i)) i++;
    int x = a.length() >= b.length() ? i+1 : i, y = b.length() >= a.length() ? i+1 : i;
    return a.substring(Math.min(x, a.length())).equals(b.substring(Math.min(y, b.length())));
  }
  static int score(String want, String name) {
    if (name.equalsIgnoreCase(want)) return 4;
    String low = "|" + name.toLowerCase().trim() + "|";
    for (String g : new String[]{"|my mom|mom|mum|mother|مامان|مادر|مام|مای مام|مای مامی|", "|dad|daddy|my dad|father|بابا|پدر|دد|مای دد|"})
      if (g.contains("|" + want + "|") && g.contains(low)) return 3;
    if (want.length() > 3 && name.contains(want)) return 2;
    String w = bones(want); if (w.length() < 2) return 0;
    if (bones(name).equals(w)) return 3;
    int best = 0;
    for (String part : name.split(" ")) {
      String p = bones(part);
      if (p.equals(w)) best = 2; else if (best == 0 && near(p, w)) best = 1;
    }
    return best;
  }
}
