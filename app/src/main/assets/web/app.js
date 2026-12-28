function out(t){ document.getElementById('out').textContent = t; }
function evalFen(){
  const fen = document.getElementById('fen').value.trim();
  if (window.AndroidBridge && AndroidBridge.evalFen) {
    out('Native eval: ' + AndroidBridge.evalFen(fen));
  } else {
    let score = 0;
    const map = {P:10,N:30,B:30,R:50,Q:90,K:0,p:-10,n:-30,b:-30,r:-50,q:-90,k:0};
    for (const ch of fen.split(' ')[0]) if (map[ch] !== undefined) score += map[ch];
    out('JS eval: ' + score);
  }
}
function hintFen(){
  const fen = document.getElementById('fen').value.trim();
  if (window.AndroidBridge && AndroidBridge.bestMove) {
    out('Best: ' + AndroidBridge.bestMove(fen));
  } else out('Best: e2e4 (placeholder)');
}
