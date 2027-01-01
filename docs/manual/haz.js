// Hace el manual en PDF: NODE_PATH=$(npm root -g) node docs/manual/haz.js salida.pdf
const { chromium } = require('playwright'), fs = require('fs'), path = require('path');
(async () => {
  const icono = fs.readFileSync(path.join(__dirname, '../icono/totalkey.svg'), 'utf8');
  const tmp = path.join(__dirname, '.manual.html');
  fs.writeFileSync(tmp, fs.readFileSync(path.join(__dirname, 'manual.html'), 'utf8').replace('@ICONO@', icono));
  const b = await chromium.launch(), p = await b.newPage();
  await p.goto('file://' + tmp);
  await p.pdf({ path: process.argv[2], preferCSSPageSize: true, printBackground: true, tagged: true, outline: true, displayHeaderFooter: true, headerTemplate: '<span></span>',
    footerTemplate: '<div style="font:8px sans-serif;color:#8a7684;width:100%;text-align:center">TotalKey · manual · página <span class="pageNumber"></span></div>' });
  await b.close(); fs.unlinkSync(tmp);
})();
