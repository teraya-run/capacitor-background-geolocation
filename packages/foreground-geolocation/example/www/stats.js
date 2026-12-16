// Figures of the test app. Pure: no DOM, no plugin, the caller gives the clock. The report never
// holds a coordinate.
//
// The definitions follow a common browser-side field diagnostic so that a run here can be compared
// with a run of a web page using `navigator.geolocation`: a percentile is the nearest rank, a speed
// under 0.3 m/s counts as "zero", and "accuracy over 25 m" is strict.
(function (root) {
  const SLOW_SPEED_MPS = 0.3;
  const SPREAD_WINDOW_MS = 5000;

  function percentile(values, share) {
    if (values.length === 0) return null;
    const sorted = [...values].sort((a, b) => a - b);
    return sorted[Math.min(sorted.length - 1, Math.max(0, Math.ceil(share * sorted.length) - 1))];
  }

  // Circular standard deviation of directions, in degrees; null without any.
  function spread(degrees) {
    if (degrees.length === 0) return null;
    let x = 0;
    let y = 0;
    for (const deg of degrees) {
      x += Math.cos((deg * Math.PI) / 180);
      y += Math.sin((deg * Math.PI) / 180);
    }
    const length = Math.min(1, Math.hypot(x, y) / degrees.length);
    return length <= 0 ? 180 : Math.min(180, (Math.sqrt(-2 * Math.log(length)) * 180) / Math.PI);
  }

  const present = (value) => typeof value === 'number' && Number.isFinite(value) && value >= 0;
  const fixed = (value, digits = 0) => (value === null || value === undefined ? '-' : value.toFixed(digits));
  const share = (count, total) => (total === 0 ? '-' : `${Math.round((100 * count) / total)}%`);
  const both = (values) => `${fixed(percentile(values, 0.5))} / ${fixed(percentile(values, 0.95))}`;

  class Segment {
    constructor(name, startedAt) {
      this.name = name;
      this.startedAt = startedAt;
      this.endedAt = null;
      this.positions = 0;
      this.repeated = 0;
      this.firstAt = null;
      this.lastAt = null;
      this.lastTime = null;
      this.intervals = [];
      this.ages = [];
      this.accuracies = [];
      this.speeds = [];
      this.speedAccuracies = [];
      this.bearingAccuracies = [];
      this.withBearing = 0;
      this.withBearingMoving = 0;
      this.mocks = 0;
      this.androidProviders = new Set();
      this.headings = [];
      this.pauses = 0;
    }

    // `now` is the wall clock at arrival, comparable with `position.time`.
    add(position, now) {
      this.positions += 1;
      if (this.lastTime !== null && position.time <= this.lastTime) this.repeated += 1;
      if (this.lastAt !== null) this.intervals.push(now - this.lastAt);
      if (this.firstAt === null) this.firstAt = now;
      this.lastAt = now;
      this.lastTime = position.time;
      this.ages.push(now - position.time);
      if (present(position.accuracy)) this.accuracies.push(position.accuracy);
      if (present(position.speed)) this.speeds.push(position.speed);
      if (present(position.speedAccuracy)) this.speedAccuracies.push(position.speedAccuracy);
      if (present(position.bearingAccuracy)) this.bearingAccuracies.push(position.bearingAccuracy);
      if (present(position.bearing)) {
        this.withBearing += 1;
        // A browser gives no direction at speed zero: the figure to compare with one.
        if (position.speed !== 0) this.withBearingMoving += 1;
        this.headings.push({ at: now, deg: position.bearing });
      }
      this.headings = this.headings.filter((h) => now - h.at <= SPREAD_WINDOW_MS);
      if (position.isMock) this.mocks += 1;
      if (position.androidProvider) this.androidProviders.add(position.androidProvider);
    }

    report(now) {
      const end = this.endedAt === null ? now : this.endedAt;
      const total = this.accuracies.length;
      const over = (bound) => share(this.accuracies.filter((a) => a > bound).length, total);
      return [
        `== ${this.name} ${Math.max(0, Math.round((end - this.startedAt) / 1000))}s`,
        `received ${this.positions}  repeated ${this.repeated}  paused ${this.pauses} times`,
        `first position after ${this.firstAt === null ? '-' : `${((this.firstAt - this.startedAt) / 1000).toFixed(1)}s`}`,
        `interval ms (med/p95) ${both(this.intervals)}`,
        `age ms (med/p95) ${both(this.ages)}`,
        `accuracy m (min/med/max) ${fixed(percentile(this.accuracies, 0))} / ${fixed(percentile(this.accuracies, 0.5))} / ${fixed(percentile(this.accuracies, 1))}`,
        `over 25m ${over(25)}  over 50m ${over(50)}`,
        `with speed ${share(this.speeds.length, this.positions)}  with direction ${share(this.withBearingMoving, this.positions)}`,
        `raw direction, including at speed zero ${share(this.withBearing, this.positions)}`,
        `speed med ${fixed(percentile(this.speeds, 0.5), 1)} m/s  zero ${share(this.speeds.filter((v) => v < SLOW_SPEED_MPS).length, this.speeds.length)}  exact zero ${share(this.speeds.filter((v) => v === 0).length, this.speeds.length)}`,
        `speed accuracy ${share(this.speedAccuracies.length, this.positions)}  med ${fixed(percentile(this.speedAccuracies, 0.5), 1)} m/s`,
        `direction accuracy ${share(this.bearingAccuracies.length, this.positions)}  med ${fixed(percentile(this.bearingAccuracies, 0.5))} deg`,
        `direction spread 5s ${fixed(spread(this.headings.filter((h) => end - h.at <= SPREAD_WINDOW_MS).map((h) => h.deg)))}`,
        `android provider ${[...this.androidProviders].join(', ') || '-'}  simulated ${this.mocks}`,
      ].join('\n');
    }
  }

  // Positions are added to the current segment and to the total; a new segment does not restart
  // the positioning.
  class Run {
    constructor(name, now) {
      this.total = new Segment('total', now);
      this.segments = [new Segment(name, now)];
    }

    get current() {
      return this.segments[this.segments.length - 1];
    }

    add(position, now) {
      this.total.add(position, now);
      this.current.add(position, now);
    }

    paused() {
      this.total.pauses += 1;
      this.current.pauses += 1;
    }

    mark(name, now) {
      this.current.endedAt = now;
      this.segments.push(new Segment(name, now));
    }

    stop(now) {
      this.current.endedAt = now;
      this.total.endedAt = now;
    }

    report(now, context) {
      const segments = this.segments.length > 1 ? this.segments : [];
      return [...context, ...[this.total, ...segments].map((s) => s.report(now))].join('\n');
    }
  }

  const api = { percentile, spread, Run };
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
  else root.LabStats = api;
})(this);
