type SuspensionFields = {
  suspendedUntil: Date | null;
  suspendedIndefinitely: boolean;
};

/** A suspension ends by itself once suspendedUntil has passed, so no scheduled job is needed. */
export function isSuspended(user: SuspensionFields): boolean {
  return user.suspendedIndefinitely || (user.suspendedUntil !== null && user.suspendedUntil > new Date());
}

/** Error for a suspended account; the app shows the end date in the user's own time zone. */
export function suspendedError(user: SuspensionFields) {
  return {
    code: 'ACCOUNT_SUSPENDED',
    message: user.suspendedIndefinitely
      ? 'Your account is suspended.'
      : `Your account is suspended until ${user.suspendedUntil!.toISOString()}.`,
    suspendedUntil: user.suspendedIndefinitely ? null : user.suspendedUntil,
    indefinite: user.suspendedIndefinitely,
  };
}
