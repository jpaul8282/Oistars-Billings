import http from 'node:http';
import { readFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { PayoutLedger } from './ledger.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const INDEX_HTML_PATH = path.join(__dirname, '..', 'public', 'index.html');

const PORT = Number(process.env.PORT || 8080);
const HOST = process.env.HOST || '0.0.0.0';

function readJson(req) {
  return new Promise((resolve, reject) => {
    let body = '';
    req.on('data', (chunk) => {
      body += chunk;
      if (body.length > 1_000_000) {
        reject(Object.assign(new Error('Request body too large'), { status: 413 }));
        req.destroy();
      }
    });
    req.on('end', () => {
      if (!body.trim()) return resolve({});
      try {
        resolve(JSON.parse(body));
      } catch {
        reject(Object.assign(new Error('Invalid JSON body'), { status: 400 }));
      }
    });
    req.on('error', reject);
  });
}

function sendJson(res, status, payload) {
  res.writeHead(status, { 'Content-Type': 'application/json' });
  res.end(JSON.stringify(payload));
}

export function createServer(ledger = new PayoutLedger()) {
  return http.createServer(async (req, res) => {
    try {
      const url = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
      const { pathname, searchParams } = url;

      if (req.method === 'GET' && (pathname === '/' || pathname === '/index.html')) {
        const html = await readFile(INDEX_HTML_PATH, 'utf8');
        res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
        return res.end(html);
      }
      if (req.method === 'GET' && pathname === '/health') {
        return sendJson(res, 200, { status: 'ok', service: 'oistars-payout-server' });
      }
      if (req.method === 'GET' && pathname === '/api/balance') {
        const currency = (searchParams.get('currency') || 'EUR').toUpperCase();
        return sendJson(res, 200, ledger.getBalance(currency));
      }
      if (req.method === 'GET' && pathname === '/api/destinations') {
        return sendJson(res, 200, { destinations: ledger.destinations });
      }
      if (req.method === 'POST' && pathname === '/api/destinations') {
        const body = await readJson(req);
        return sendJson(res, 201, ledger.addDestination(body));
      }
      if (req.method === 'POST' && pathname === '/api/funding') {
        const body = await readJson(req);
        return sendJson(res, 201, ledger.recordFunding(body));
      }
      if (req.method === 'GET' && pathname === '/api/payouts') {
        return sendJson(res, 200, { payouts: ledger.payouts });
      }
      if (req.method === 'POST' && pathname === '/api/payouts') {
        const body = await readJson(req);
        return sendJson(res, 201, ledger.requestPayout(body));
      }
      const transitionMatch = pathname.match(/^\/api\/payouts\/([^/]+)\/transition$/);
      if (req.method === 'POST' && transitionMatch) {
        const body = await readJson(req);
        return sendJson(res, 200, ledger.transitionPayout(transitionMatch[1], body.status, body.notes));
      }

      return sendJson(res, 404, { error: 'Not found' });
    } catch (err) {
      return sendJson(res, err.status || 500, { error: err.message || 'Internal server error' });
    }
  });
}

if (import.meta.url === `file://${process.argv[1]}`) {
  const server = createServer();
  server.listen(PORT, HOST, () => {
    console.log(`Oistars payout server listening on http://${HOST}:${PORT}`);
  });
}
