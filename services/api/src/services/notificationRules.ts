// Who hears about what. The notification list (GET /notifications) and push use the same rules,
// so a phone never gets a push for something the list doesn't show, or the other way round.
export const FOR_CUSTOMER = ['ACCEPTED', 'DECLINED', 'TIME_PROPOSED', 'ON_THE_WAY', 'STARTED', 'EXTRA_REQUESTED', 'COMPLETED', 'CHECK_CLOSED', 'CANCELLED'];
export const FOR_TECHNICIAN = ['BOOKED', 'CANCELLED', 'PROPOSAL_ACCEPTED', 'PROPOSAL_REJECTED', 'EXTRA_APPROVED', 'EXTRA_DECLINED', 'PAID'];
// Plan visits: the technician's answers and visits for the customer, new-time requests for the technician.
// They reach the app as PLAN_<type> (PLAN_RESCHEDULE_REQUESTED, PLAN_STARTED...).
export const PLAN_FOR_CUSTOMER = ['RESCHEDULE_ACCEPTED', 'RESCHEDULE_DECLINED', 'STARTED', 'COMPLETED'];
export const PLAN_FOR_TECHNICIAN = ['RESCHEDULE_REQUESTED'];

type Audience = 'CUSTOMER' | 'TECHNICIAN';

/** Only what someone else did: a customer's own cancel isn't news to them. */
const audiences = (type: string, actorRole: string | null, customer: string[], technician: string[]): Audience[] => [
  ...(customer.includes(type) && actorRole !== 'CUSTOMER' ? ['CUSTOMER' as const] : []),
  ...(technician.includes(type) && actorRole !== 'TECHNICIAN' ? ['TECHNICIAN' as const] : []),
];

export const bookingAudiences = (type: string, actorRole: string | null) => audiences(type, actorRole, FOR_CUSTOMER, FOR_TECHNICIAN);
export const planAudiences = (type: string, actorRole: string | null) => audiences(type, actorRole, PLAN_FOR_CUSTOMER, PLAN_FOR_TECHNICIAN);
