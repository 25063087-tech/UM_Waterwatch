// Site condition, proposal section 6.3, with the proposed answer to decision 1 in
// docs/firestore-schema.md. The seed writes it so the demo map is coloured before
// Track 2's condition function exists; that function overwrites it on the next run.
// If Track 2 changes the rule, change it here too.

export const CONDITION_WINDOW_DAYS = 14;
const MIN_OBSERVATIONS = 3;

const POLLUTION_INCIDENT_TYPES = new Set(['discharge', 'oil_chemical_film', 'dead_fish']);
const UNUSUAL_COLOURS = new Set(['grey']);
const BAD_SMELLS = new Set(['sewage', 'chemical']);

/**
 * @param observations observation documents at this site (all times)
 * @param incidents incident documents at this site (all times)
 * @returns { condition, conditionReason, conditionObservationCount }
 */
export function computeCondition({ observations, incidents, now }) {
  const since = now.getTime() - CONDITION_WINDOW_DAYS * 24 * 60 * 60 * 1000;
  const recent = observations.filter((o) => !o.flagged && o.createdAt.getTime() >= since);
  const recentIncidents = incidents.filter(
    (i) => i.status !== 'new' && i.createdAt.getTime() >= since,
  );
  const count = recent.length;
  const result = (condition, conditionReason) => ({
    condition,
    conditionReason,
    conditionObservationCount: count,
  });

  const pollution =
    recent.some((o) => o.film || o.deadFish) ||
    recentIncidents.some((i) => POLLUTION_INCIDENT_TYPES.has(i.type));
  if (pollution) return result('concern', 'pollution_signs');

  if (recent.filter((o) => o.litter === 'alot').length >= MIN_OBSERVATIONS) {
    return result('concern', 'heavy_litter');
  }

  const warnings = recent.filter(
    (o) => o.algae || BAD_SMELLS.has(o.smell) || UNUSUAL_COLOURS.has(o.colour) || o.litter === 'some',
  );
  if (warnings.length >= MIN_OBSERVATIONS) return result('watch', 'warning_signs');

  if (count < MIN_OBSERVATIONS) return result('no_data', 'too_few_observations');
  return result('good', 'no_issues');
}
