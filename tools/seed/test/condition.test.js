// Site condition rule, proposal 6.3. Cases match TC-06 and TC-07.

import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { computeCondition } from '../src/condition.js';

const now = new Date('2026-12-13T04:00:00Z');
const daysAgo = (days) => new Date(now.getTime() - days * 24 * 60 * 60 * 1000);

const clean = (overrides = {}) => ({
  colour: 'clear',
  clarity: 'clear',
  smell: 'none',
  litter: 'none',
  film: false,
  algae: false,
  deadFish: false,
  flagged: false,
  createdAt: daysAgo(1),
  ...overrides,
});

const condition = (observations, incidents = []) =>
  computeCondition({ observations, incidents, now });

describe('computeCondition', () => {
  it('no data with fewer than 3 observations in 14 days (TC-07)', () => {
    assert.deepEqual(condition([clean(), clean()]), {
      condition: 'no_data',
      conditionReason: 'too_few_observations',
      conditionObservationCount: 2,
    });
  });

  it('good with 3 clean observations', () => {
    assert.equal(condition([clean(), clean(), clean()]).condition, 'good');
  });

  it('concern with 3 "a lot of litter" observations (TC-06)', () => {
    const result = condition([1, 2, 3].map(() => clean({ litter: 'alot' })));
    assert.equal(result.condition, 'concern');
    assert.equal(result.conditionReason, 'heavy_litter');
  });

  it('concern from a single film or dead fish observation, even with few observations', () => {
    assert.equal(condition([clean({ film: true })]).conditionReason, 'pollution_signs');
    assert.equal(condition([clean({ deadFish: true })]).conditionReason, 'pollution_signs');
  });

  it('concern from a pollution incident that has moved past new', () => {
    const incident = { type: 'discharge', status: 'assigned', createdAt: daysAgo(2) };
    assert.equal(condition([], [incident]).conditionReason, 'pollution_signs');
    assert.equal(condition([], [{ ...incident, status: 'new' }]).condition, 'no_data');
    assert.equal(condition([], [{ ...incident, type: 'litter_buildup' }]).condition, 'no_data');
  });

  it('watch with 3 observations of algae, bad smell, unusual colour or some litter', () => {
    const result = condition([
      clean({ algae: true }),
      clean({ smell: 'sewage' }),
      clean({ colour: 'grey' }),
    ]);
    assert.equal(result.condition, 'watch');
    assert.equal(result.conditionReason, 'warning_signs');
    assert.equal(condition([1, 2, 3].map(() => clean({ litter: 'some' }))).condition, 'watch');
  });

  it('a chemical smell is a warning sign', () => {
    assert.equal(condition([1, 2, 3].map(() => clean({ smell: 'chemical' }))).condition, 'watch');
  });

  it('green and brown water and an earthy smell are not warning signs', () => {
    const result = condition([clean({ colour: 'green' }), clean({ colour: 'brown' }), clean({ smell: 'earthy' })]);
    assert.equal(result.condition, 'good');
  });

  it('ignores flagged observations and anything older than 14 days', () => {
    const result = condition([
      clean({ film: true, flagged: true }),
      clean({ film: true, createdAt: daysAgo(15) }),
      clean(),
      clean(),
      clean(),
    ]);
    assert.equal(result.condition, 'good');
    assert.equal(result.conditionObservationCount, 3);
  });
});
