# Razorpay billing (Test Mode)

Completing a consultation automatically creates a bill for a positive pending
fee. Listing bills also creates missing bills for eligible completed
consultations. Consultations with other payment statuses or zero fees are
skipped for review. The bill snapshots the
consultation's `fees_data.totalAmount` in paise. All admin routes require an ADMIN
token for the selected hospital.

## Configuration

Set `RAZORPAY_KEY_ID` and `RAZORPAY_KEY_SECRET` in the backend process environment.
Use Test Mode credentials. Restart the backend after changing environment variables.
The polling job needs only these two keys. It checks unpaid links every 60 seconds
after the previous run finishes, starting 15 seconds after startup. Configure
`razorpay.polling.delay-ms`, `razorpay.polling.initial-delay-ms` and
`razorpay.polling.enabled` in application properties to adjust or disable polling.

Apply [create-payment-billing.sql](../src/main/resources/db/create-payment-billing.sql)
to PostgreSQL after the consultation tables exist. The application also uses
Hibernate schema update in the default configuration.

Webhooks are optional. To use them, set `RAZORPAY_WEBHOOK_SECRET` to the separate
secret entered in Razorpay and configure a public HTTPS webhook URL in Test Mode:
`https://YOUR_HOST/api/payments/razorpay/webhook`. Subscribe to
`payment_link.paid`. Localhost cannot receive Razorpay webhooks directly; use a
public staging host or an allowed tunnel. Keep all secrets out of Git.

## Admin flow

1. GET `/api/admin/bills` for the dashboard. Eligible completed consultations
   appear automatically. GET `/api/admin/bills/{id}` for details.
2. POST `/api/admin/bills` with `{"consultationId": 123}` remains available
   for explicit creation; repeating it returns the same bill.
3. POST `/api/admin/bills/{id}/plan` with `{"installmentCount": 1}` for full
   payment or `{"installmentCount": 3}` for installments. A selected plan cannot
   be changed through this API.
4. POST `/api/admin/bills/{id}/installments/1/link`. Show the returned
   `paymentUrl` to the admin to share with the patient. After payment is
   confirmed, generate links for installments 2 and 3 in sequence.
5. The polling job checks the link and captured payment through Razorpay before
   recording it. GET the bill again to refresh
   the paid and outstanding amounts. POST `/api/admin/bills/{id}/reconcile`
   can refresh linked installments immediately.

All monetary fields in API responses use integer paise. For example, 55000
means ₹550. The last installment receives any rounding remainder. Bill statuses
are PENDING, PARTIALLY_PAID and PAID; OVERDUE requires a due date and is not
implemented. Link expiry, cancellation, refunds and plan changes are not yet
managed by this API.

Import the Billing Postman collection and set `baseUrl`, `adminToken`,
`consultationId` and `billId` as appropriate. The admin dashboard can use these
routes to implement the collection dialog and refresh balances.
