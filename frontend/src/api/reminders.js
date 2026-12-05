import client from './client'

export function getReminders(applicationId) {
  return client.get(`/applications/${applicationId}/reminders`).then((res) => res.data)
}

export function createReminder(applicationId, data) {
  return client.post(`/applications/${applicationId}/reminders`, data).then((res) => res.data)
}

export function deleteReminder(id) {
  return client.delete(`/reminders/${id}`)
}
