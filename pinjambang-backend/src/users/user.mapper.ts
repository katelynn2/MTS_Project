import type { users } from '../generated/prisma/client.js';

/** Public view of a user: never exposes the password hash. */
export function toPublicUser(u: users) {
  return {
    user_id: u.user_id,
    student_id: u.student_id,
    student_name: u.student_name,
    student_email: u.student_email,
    created_at: u.created_at,
  };
}
