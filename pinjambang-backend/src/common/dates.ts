/** Today's date at 00:00 UTC, matching how @db.Date columns are stored. */
export function todayUtc(): Date {
  const now = new Date();
  return new Date(Date.UTC(now.getFullYear(), now.getMonth(), now.getDate()));
}
