const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.resolve(__dirname, '..');
const html = fs.readFileSync(path.join(root, 'index.html'), 'utf8');
const app = fs.readFileSync(path.join(root, 'app.js'), 'utf8');
const dockerfile = fs.readFileSync(path.join(root, 'Dockerfile'), 'utf8');
const styles = fs.readFileSync(path.join(root, 'style.css'), 'utf8');

test('every browser script and app DOM reference exists in the page and Docker image', () => {
  const ids = new Set([...html.matchAll(/\bid="([^"]+)"/g)].map(match => match[1]));
  const missingIds = [...app.matchAll(/document\.getElementById\('([^']+)'\)/g)]
    .map(match => match[1]).filter(id => !ids.has(id));
  assert.deepEqual(missingIds, []);

  const scripts = [...html.matchAll(/<script src="([^"]+)"/g)].map(match => match[1]);
  for (const script of scripts) {
    assert.equal(fs.existsSync(path.join(root, script)), true, `missing browser script: ${script}`);
    assert.match(dockerfile, new RegExp(`COPY ${script.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')} `), `Docker image does not include ${script}`);
  }
  assert.match(dockerfile, /COPY nginx\.conf \/etc\/nginx\/conf\.d\/default\.conf/);
});

test('mobile page has viewport sizing, pinned voice controls, and editable message preview', () => {
  assert.match(html, /name="viewport"/);
  assert.match(html, /id="phoneClock"/);
  assert.match(html, /id="whatsappMessagePreview"/);
  assert.match(styles, /height:\s*100dvh/);
  assert.match(styles, /position:\s*sticky;\s*bottom:\s*0/s);
  assert.match(styles, /\.message-editor textarea/);
});
