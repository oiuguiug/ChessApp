cmake_minimum_required(VERSION 3.18)
project(nativeeval LANGUAGES CXX)
add_library(nativeeval SHARED native_eval.cpp)
target_compile_options(nativeeval PRIVATE -O2 -Wall)

mkdir -p app/src/main/java/com/example/chessapp
cat > app/src/main/java/com/example/chessapp/NativeBridge.java <<'EOF'
package com.example.chessapp;

public final class NativeBridge {
    static {
        System.loadLibrary("nativeeval");
    }
    private NativeBridge() {}
    public static native int evalBoard(String fen);
}
mkdir -p app/src/main/assets/web
cat > app/src/main/assets/web/index.html <<'EOF'
<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1"/>
<title>Chess Lab</title>
<link rel="stylesheet" href="style.css"/>
</head>
<body>
  <header><h1>Chess &amp; Checkers Lab</h1></header>
  <main>
    <section class="card">
      <h2>تقييم FEN</h2>
      <input id="fen" value="rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w - - 0 1"/>
      <div class="row">
        <button onclick="evalFen()">تقييم</button>
        <button onclick="hintFen()">أفضل نقلة</button>
      </div>
      <pre id="out">جاهز</pre>
    </section>
  </main>
  <script src="app.js"></script>
</body>
</html>
