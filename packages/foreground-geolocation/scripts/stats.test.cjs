// Tests of the figures shown by the test app: `npm run test:lab`. Synthetic values only.
const assert = require('node:assert/strict');
const test = require('node:test');

const { percentile, spread, Run } = require('../example/www/stats.js');

const position = (time, extra = {}) => ({
  time,
  latitude: 0.123456,
  longitude: 1.654321,
  accuracy: 10,
  speed: null,
  bearing: null,
  speedAccuracy: null,
  bearingAccuracy: null,
  isMock: false,
  androidProvider: 'fused',
  ...extra,
});

test('percentile is the nearest rank', () => {
  assert.equal(percentile([], 0.5), null);
  assert.equal(percentile([4, 1, 3, 2], 0.5), 2);
  assert.equal(percentile([4, 1, 3, 2], 0.95), 4);
});

test('spread is circular', () => {
  assert.ok(spread([359, 1]) < 2);
  assert.equal(spread([]), null);
});

test('an absent value is never counted as zero', () => {
  const run = new Run('walking', 0);
  run.add(position(1000), 1100);
  run.add(position(2000, { speed: 0 }), 2100);
  run.add(position(3000, { speed: 1.4, bearing: 90 }), 3100);
  const report = run.report(4000, []);

  assert.match(report, /with speed 67% {2}with direction 33%/);
  assert.match(report, /zero 50% {2}exact zero 50%/);
});

test('a direction at speed zero is left out of the browser-comparable figure', () => {
  const run = new Run('walking', 0);
  run.add(position(1000, { speed: 0, bearing: 0 }), 1100);
  const report = run.report(2000, []);

  assert.match(report, /with direction 0%/);
  assert.match(report, /raw direction, including at speed zero 100%/);
});

test('segments are reported apart and together', () => {
  const run = new Run('walking', 0);
  run.add(position(1000, { accuracy: 30 }), 1000);
  run.mark('with stops', 1500);
  run.add(position(2000, { accuracy: 60 }), 2000);
  run.stop(3000);
  const [total, walking, stops] = run.report(9000, []).split('== ').slice(1);

  assert.match(total, /^total 3s\nreceived 2/);
  assert.match(total, /over 25m 100% {2}over 50m 50%/);
  assert.match(walking, /^walking 2s\nreceived 1/);
  assert.match(stops, /^with stops 2s\nreceived 1/);
});

test('the report holds no coordinate', () => {
  const run = new Run('walking', 0);
  run.add(position(1000, { speed: 1, bearing: 10 }), 1100);

  assert.doesNotMatch(run.report(2000, []), /0\.123|1\.654/);
});
