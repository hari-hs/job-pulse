import { useEffect, useState } from 'react'
import { createReminder, deleteReminder, getReminders } from '../../api/reminders'

function localDateTimeValue(date) {
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000)
  return local.toISOString().slice(0, 16)
}

export default function RemindersModal({ application, onClose }) {
  const [reminders, setReminders] = useState([])
  const [remindAt, setRemindAt] = useState('')
  const [message, setMessage] = useState('')
  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [deleting, setDeleting] = useState(null)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')

  async function loadReminders() {
    setError('')
    try {
      setReminders(await getReminders(application.id))
    } catch {
      setError('Failed to load reminders.')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadReminders()
  }, [application.id])

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')
    setSuccess('')
    const scheduledDate = new Date(remindAt)
    if (!remindAt || Number.isNaN(scheduledDate.getTime()) || scheduledDate <= new Date()) {
      setError('Choose a date and time in the future.')
      return
    }

    setSubmitting(true)
    try {
      await createReminder(application.id, {
        remindAt: scheduledDate.toISOString(),
        message: message.trim() || null,
      })
      setRemindAt('')
      setMessage('')
      setSuccess('Reminder created.')
      await loadReminders()
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to create reminder. Please try again.')
    } finally {
      setSubmitting(false)
    }
  }

  async function handleDelete(id) {
    setError('')
    setSuccess('')
    setDeleting(id)
    try {
      await deleteReminder(id)
      setReminders((items) => items.filter((item) => item.id !== id))
      setSuccess('Reminder deleted.')
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to delete reminder.')
    } finally {
      setDeleting(null)
    }
  }

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <section className="modal reminders-modal" role="dialog" aria-modal="true" aria-labelledby="reminders-title" onClick={(e) => e.stopPropagation()}>
        <h2 id="reminders-title">Reminders — {application.companyName} / {application.jobTitle}</h2>

        <form className="reminder-form" onSubmit={handleSubmit}>
          <label>
            Schedule for *
            <input
              type="datetime-local"
              value={remindAt}
              min={localDateTimeValue(new Date())}
              onChange={(e) => setRemindAt(e.target.value)}
              required
            />
          </label>
          <label>
            Message <span className="field-hint">(optional)</span>
            <textarea value={message} onChange={(e) => setMessage(e.target.value)} rows={2} maxLength={500} />
          </label>
          <button type="submit" disabled={submitting}>
            {submitting ? 'Creating…' : 'Create reminder'}
          </button>
        </form>

        {error && <p className="error" role="alert">{error}</p>}
        {success && <p className="success" role="status">{success}</p>}

        <h3>Scheduled reminders</h3>
        {loading ? <p>Loading reminders…</p> : error ? null : reminders.length === 0 ? (
          <p className="empty-state">No reminders for this application yet.</p>
        ) : (
          <ul className="reminder-list">
            {reminders.map((reminder) => (
              <li key={reminder.id}>
                <div>
                  <strong>{new Date(reminder.remindAt).toLocaleString()}</strong>
                  <span className={`status-badge reminder-status-${reminder.status.toLowerCase()}`}>{reminder.status}</span>
                  {reminder.message && <p className="history-note">{reminder.message}</p>}
                  {reminder.sentAt && <p className="history-note">Sent {new Date(reminder.sentAt).toLocaleString()}</p>}
                </div>
                <button type="button" className="danger" disabled={deleting === reminder.id} onClick={() => handleDelete(reminder.id)}>
                  {deleting === reminder.id ? 'Deleting…' : 'Delete'}
                </button>
              </li>
            ))}
          </ul>
        )}

        <div className="modal-actions">
          <button type="button" onClick={onClose}>Close</button>
        </div>
      </section>
    </div>
  )
}
