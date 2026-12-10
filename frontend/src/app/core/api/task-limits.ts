/**
 * Text length limits, in characters after trimming. They mirror the backend's `TaskLimits` (Java) and the
 * database column lengths; `TextLimitsContractTest` keeps those two in sync, so change all three together.
 */
// "as const" freezes the object and keeps the exact numbers as types.
export const TASK_LIMITS = {
  // Property titleMax: 200.
  titleMax: 200,
  descriptionMax: 5000,
  commentMax: 2000,
} as const;
