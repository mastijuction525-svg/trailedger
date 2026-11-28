const http = require('http');
const fs = require('fs');
const path = require('path');

const port = Number(process.env.PORT || 8123);
const file = path.join(__dirname, 'index.html');

http.createServer((req, res) => {
  res.writeHead(200, {
    'Content-Type': 'text/html; charset=utf-8',
    'Cache-Control': 'no-store'
  });
  fs.createReadStream(file).pipe(res);
}).listen(port, '127.0.0.1', () => {
  console.log(`TrailLedger UI preview: http://127.0.0.1:${port}`);
});
