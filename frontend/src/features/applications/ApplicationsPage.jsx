import { useCallback, useEffect, useRef, useState } from 'react'
import {
  changeApplicationStatus,
  createApplication,
  deleteApplication,
  getApplications,
  updateApplication,
} from '../../api/applications'
import ApplicationList from './ApplicationList'
import ApplicationForm from './ApplicationForm'
import ApplicationFilters from './ApplicationFilters'
import PaginationControls from './PaginationControls'
import StatusHistoryModal from './StatusHistoryModal'
import RemindersModal from './RemindersModal'

const EMPTY_FILTERS = { company: '', q: '', status: '', dateFrom: '', dateTo: '' }

export default function ApplicationsPage() {
  const [filters, setFilters] = useState(EMPTY_FILTERS)
  const [page, setPage] = useState(0)
  const [sortBy, setSortBy] = useState('createdAt')
  const [sortDirection, setSortDirection] = useState('desc')
  const [pageData, setPageData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [deletingId, setDeletingId] = useState(null)
  const [editing, setEditing] = useState(null) // null | 'new' | application object
  const [viewingHistoryFor, setViewingHistoryFor] = useState(null) // null | application object
  const [viewingRemindersFor, setViewingRemindersFor] = useState(null)
  const requestVersion = useRef(0)

  const load = useCallback(async () => {
    const version = ++requestVersion.current
    setLoading(true)
    setError('')
    try {
      const data = await getApplications({ ...filters, page, sortBy, sortDirection })
      if (version === requestVersion.current) setPageData(data)
    } catch {
      if (version === requestVersion.current) setError('Failed to load applications.')
    } finally {
      if (version === requestVersion.current) setLoading(false)
    }
  }, [filters, page, sortBy, sortDirection])

  useEffect(() => {
    load()
  }, [load])

  function handleFiltersChange(next) {
    setFilters(next)
    setPage(0) // a changed filter invalidates the current page position
  }

  async function handleSave(formData) {
    if (editing === 'new') {
      await createApplication(formData)
    } else {
      await updateApplication(editing.id, formData)
    }
    setEditing(null)
    await load()
  }

  async function handleDelete(id) {
    if (!window.confirm('Delete this application?')) {
      return
    }
    setDeletingId(id)
    setError('')
    try {
      await deleteApplication(id)
      if (page > 0 && pageData.content.length === 1) {
        setPage(page - 1)
      } else {
        await load()
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to delete application.')
    } finally {
      setDeletingId(null)
    }
  }

  async function handleStatusChange(app, newStatus) {
    if (newStatus === app.status) {
      return
    }
    try {
      await changeApplicationStatus(app.id, newStatus, null)
      await load()
    } catch {
      setError('Failed to update status.')
    }
  }

  const filtersActive = Object.values(filters).some(Boolean)

  return (
    <>
      <div className="toolbar">
        <button type="button" onClick={() => setEditing('new')}>
          + New Application
        </button>
      </div>

      <ApplicationFilters filters={filters} onChange={handleFiltersChange} />

      <div className="sort-controls">
        <label>
          Sort by
          <select value={sortBy} onChange={(event) => { setSortBy(event.target.value); setPage(0) }}>
            <option value="createdAt">Date added</option>
            <option value="appliedDate">Applied date</option>
            <option value="companyName">Company</option>
            <option value="jobTitle">Job title</option>
            <option value="status">Status</option>
          </select>
        </label>
        <label>
          Order
          <select value={sortDirection} onChange={(event) => { setSortDirection(event.target.value); setPage(0) }}>
            <option value="desc">Descending</option>
            <option value="asc">Ascending</option>
          </select>
        </label>
      </div>

      {error && <p className="error">{error}</p>}

      {loading ? (
        <p>Loading…</p>
      ) : pageData.content.length === 0 ? (
        <p className="empty-state">
          {filtersActive ? 'No applications match your filters.' : 'No applications yet. Add your first one above.'}
        </p>
      ) : (
        <ApplicationList
          applications={pageData.content}
          onEdit={setEditing}
          onDelete={handleDelete}
          deletingId={deletingId}
          onStatusChange={handleStatusChange}
          onViewHistory={setViewingHistoryFor}
          onViewReminders={setViewingRemindersFor}
        />
      )}

      <PaginationControls
        page={pageData.page}
        totalPages={pageData.totalPages}
        totalElements={pageData.totalElements}
        onPageChange={setPage}
      />

      {editing && (
        <ApplicationForm
          initial={editing === 'new' ? null : editing}
          onSave={handleSave}
          onCancel={() => setEditing(null)}
        />
      )}

      {viewingHistoryFor && (
        <StatusHistoryModal application={viewingHistoryFor} onClose={() => setViewingHistoryFor(null)} />
      )}

      {viewingRemindersFor && (
        <RemindersModal application={viewingRemindersFor} onClose={() => setViewingRemindersFor(null)} />
      )}
    </>
  )
}
