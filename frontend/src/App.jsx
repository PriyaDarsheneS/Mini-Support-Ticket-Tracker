import { useCallback, useEffect, useMemo, useState } from 'react'
import { createTicket, deleteTicket, errorMessage, getDashboardStatistics, getTickets, updateTicketStatus } from './api/tickets'

const statuses = ['OPEN', 'IN_PROGRESS', 'RESOLVED']
const priorities = ['LOW', 'MEDIUM', 'HIGH']

function ageLabel(createdAt, now) {
  const hours = Math.max(0, Math.floor((now - new Date(createdAt).getTime()) / 3600000))
  if (hours < 1) return 'Less than 1 hour'
  if (hours < 24) return `${hours}h old`
  const days = Math.floor(hours / 24)
  return `${days}d ${hours % 24}h old`
}

function elapsedHours(createdAt, now) {
  const hours = Math.max(0, Math.floor((now - new Date(createdAt).getTime()) / 3600000))
  return hours < 1 ? 'less than 1 hour' : `${hours} ${hours === 1 ? 'hour' : 'hours'}`
}

function App() {
  const [allTickets, setAllTickets] = useState([])
  const [filter, setFilter] = useState('')
  const [priorityFilter, setPriorityFilter] = useState('')
  const [selected, setSelected] = useState(null)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [now, setNow] = useState(Date.now())
  const [stats, setStats] = useState({ total: 0, open: 0, inProgress: 0, resolved: 0, highPriority: 0, overdue: 0 })
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [form, setForm] = useState({ title: '', description: '', priority: 'MEDIUM' })

  const refresh = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const [ticketResponse, statsResponse] = await Promise.all([getTickets(), getDashboardStatistics()])
      setAllTickets(ticketResponse.data)
      setStats(statsResponse.data)
      setSelected((current) => current ? ticketResponse.data.find((ticket) => ticket.id === current.id) || null : null)
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { refresh() }, [refresh])
  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 60_000)
    return () => window.clearInterval(timer)
  }, [])

  const tickets = useMemo(() => filter
    ? allTickets.filter((ticket) => ticket.status === filter && (!priorityFilter || ticket.priority === priorityFilter))
    : priorityFilter ? allTickets.filter((ticket) => ticket.priority === priorityFilter) : allTickets,
  [allTickets, filter, priorityFilter])

  const overdueCount = useMemo(
    () => allTickets.filter((ticket) => ticket.status === 'OPEN' && now - new Date(ticket.createdAt).getTime() > 86400000).length,
    [allTickets, now],
  )
  const unresolvedDaysCount = useMemo(
    () => allTickets.filter((ticket) => ticket.status !== 'RESOLVED' && now - new Date(ticket.createdAt).getTime() >= 2 * 86400000).length,
    [allTickets, now],
  )

  async function submitTicket(event) {
    event.preventDefault()
    setSaving(true)
    setError('')
    setNotice('')
    try {
      await createTicket(form)
      setForm({ title: '', description: '', priority: 'MEDIUM' })
      setNotice('Ticket created successfully.')
      await refresh()
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setSaving(false)
    }
  }

  async function changeStatus(ticket, status) {
    setError('')
    try {
      await updateTicketStatus(ticket.id, status, ticket.version)
      setNotice(`Ticket #${ticket.id} updated.`)
      await refresh()
    } catch (requestError) {
      setError(errorMessage(requestError))
    }
  }

  async function removeTicket(ticket) {
    if (!window.confirm(`Delete ticket #${ticket.id}? This cannot be undone.`)) return
    try {
      await deleteTicket(ticket.id)
      setSelected(null)
      setNotice(`Ticket #${ticket.id} deleted.`)
      await refresh()
    } catch (requestError) {
      setError(errorMessage(requestError))
    }
  }

  const date = (value) => new Date(value).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' })
  const urgencyExplanation = (ticket) => ticket.status === 'RESOLVED'
    ? 'RESOLVED ticket'
    : `${ticket.priority} priority, ${ticket.status === 'OPEN' ? 'open' : 'in progress'} for ${elapsedHours(ticket.createdAt, now)}`

  return (
    <main className="shell">
      <header className="topbar">
        <a className="brand" href="#" aria-label="Ticket Desk home"><span className="brand-mark">T</span><span>ticket<span className="brand-light">desk</span></span></a>
        <div className="topbar-right"><span className="live-dot" /> LIVE WORKSPACE <span className="avatar">SD</span></div>
      </header>

      <section className="welcome">
        <div><p className="eyebrow">SUPPORT OPERATIONS / OVERVIEW</p><h1>Good work starts with<br /><span>clear priorities.</span></h1><p className="intro">Your team's ticket queue, at a glance.</p></div>
        <div className="today"><span className="today-icon">◷</span><div><small>TODAY</small><strong>{new Date().toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric' })}</strong></div></div>
      </section>

      {error && <div className="alert error-alert" role="alert"><strong>System alert</strong><span>{error} If this persists, notify your administrator.</span><button onClick={() => setError('')} aria-label="Dismiss error">×</button></div>}
      {notice && <div className="alert success-alert" role="status"><span>✓</span>{notice}<button onClick={() => setNotice('')} aria-label="Dismiss message">×</button></div>}

      <section className="stats-grid" aria-label="Ticket statistics">
        {[['All tickets', stats.total, 'total', '↗'], ['Open', stats.open, 'open', '◉'], ['In progress', stats.inProgress, 'progress', '◷'], ['Resolved', stats.resolved, 'resolved', '✓']].map(([label, count, kind, icon]) =>
          <article className={`stat-card ${kind}`} key={kind}><div className="stat-top"><span>{label}</span><span className="stat-icon">{icon}</span></div><strong>{count}</strong><small>{kind === 'total' ? 'Tickets in queue' : `Currently ${label.toLowerCase()}`}</small></article>)}
      </section>

      <section className="pulse">
        <div className="pulse-icon">⌁</div><div className="pulse-copy"><span className="eyebrow">TICKET PULSE</span><strong>Queue health, in real time</strong><small>Urgency signals from your active tickets</small></div>
        <div className={`pulse-metric ${stats.highPriority ? 'pulse-warn' : ''}`}><span className="pulse-dot high-dot" />{stats.highPriority} <small>HIGH PRIORITY</small></div>
        <div className={`pulse-metric ${overdueCount ? 'pulse-danger' : ''}`}><span className="pulse-dot overdue-dot" />{overdueCount} <small>OPEN OVER 24H</small></div>
        <div className={`pulse-metric ${unresolvedDaysCount ? 'pulse-danger' : ''}`}><span className="pulse-dot overdue-dot" />{unresolvedDaysCount} <small>UNRESOLVED 2+ DAYS</small></div>
      </section>

      <div className="content-grid">
        <section className="panel list-panel">
          <div className="panel-heading ticket-list-heading"><div><p className="eyebrow">YOUR WORKSPACE</p><h2>Tickets <span className="count-pill">{tickets.length}</span></h2></div>
            <div className="list-filters">
              <label className="filter-control"><span>Status</span><select value={filter} onChange={(event) => setFilter(event.target.value)}><option value="">All</option>{statuses.map((status) => <option key={status} value={status}>{status.replace('_', ' ')}</option>)}</select></label>
              <label className="filter-control"><span>Priority</span><select value={priorityFilter} onChange={(event) => setPriorityFilter(event.target.value)}><option value="">All</option>{priorities.map((priority) => <option key={priority} value={priority}>{priority}</option>)}</select></label>
            </div>
          </div>
          {loading ? <div className="state-box"><span className="spinner" />Loading tickets…</div> :
            error ? <div className="state-box empty"><strong>Tickets are unavailable</strong><span>Check the API connection, then try again.</span><button className="retry-button" onClick={refresh}>Retry</button></div> :
            tickets.length === 0 ? <div className="state-box empty"><span className="empty-icon">▤</span><strong>{filter || priorityFilter ? 'No tickets match these filters' : 'Your queue is clear'}</strong><span>{filter || priorityFilter ? 'Try clearing one or both filters.' : 'Create a ticket to get the conversation started.'}</span></div> :
            <div className="ticket-list">{tickets.map((ticket) => {
              const overdue = ticket.status === 'OPEN' && now - new Date(ticket.createdAt).getTime() > 86400000
              const needsAttention = ticket.status !== 'RESOLVED' && now - new Date(ticket.createdAt).getTime() >= 2 * 86400000
              return <button className={`ticket-row ${selected?.id === ticket.id ? 'selected' : ''} ${overdue ? 'is-overdue' : ''} ${needsAttention ? 'needs-attention' : ''}`} key={ticket.id} onClick={() => setSelected(ticket)}>
                <span className={`priority-mark ${ticket.priority.toLowerCase()}`} />
                <span className="ticket-main"><strong>{ticket.title}</strong><span>#{ticket.id} · {urgencyExplanation(ticket)}</span></span>
                <span className={`badge status-${ticket.status.toLowerCase()}`}>{ticket.status.replace('_', ' ')}</span>
                <span className={`badge priority-${ticket.priority.toLowerCase()}`}>{ticket.priority}</span>
                <span className="ticket-age">
                  <time dateTime={ticket.createdAt} title={`Created ${date(ticket.createdAt)}`} aria-label={`Created ${date(ticket.createdAt)}`}>
                    {new Date(ticket.createdAt).toLocaleDateString(undefined, { year: '2-digit', month: 'numeric', day: 'numeric' })}
                  </time>
                  <br />
                  {needsAttention ? <span className="urgency" title="Unresolved for at least 2 days">⚠ </span> : overdue && <span className="urgency">! </span>}
                  {ageLabel(ticket.createdAt, now)}
                </span>
              </button>
            })}</div>}
        </section>

        <aside className="right-column">
          <section className="panel create-panel">
            <div className="panel-heading"><div><p className="eyebrow">NEW REQUEST</p><h2>Create a ticket</h2></div><span className="plus-icon">＋</span></div>
            <form onSubmit={submitTicket}>
              <label>Ticket title<input required maxLength="150" value={form.title} onChange={(event) => setForm({ ...form, title: event.target.value })} placeholder="What needs attention?" /></label>
              <label>Description<textarea required value={form.description} onChange={(event) => setForm({ ...form, description: event.target.value })} placeholder="Add details to help your team…" rows="4" /></label>
              <label>Priority<select value={form.priority} onChange={(event) => setForm({ ...form, priority: event.target.value })}>{priorities.map((priority) => <option key={priority}>{priority}</option>)}</select></label>
              <button className="primary-button" disabled={saving}>{saving ? 'Creating…' : 'Create ticket'}<span>→</span></button>
            </form>
          </section>

          <section className="panel details-panel">
            <div className="panel-heading"><div><p className="eyebrow">TICKET DETAILS</p><h2>{selected ? `#${selected.id}` : 'Select a ticket'}</h2></div><span className="detail-icon">⌕</span></div>
            {!selected ? <p className="detail-empty">Choose a ticket from your queue to see its details and update its status.</p> :
              <div className="detail-body"><h3>{selected.title}</h3><p className="detail-description">{selected.description}</p>
                <div className="detail-tags"><span className={`badge priority-${selected.priority.toLowerCase()}`}>{selected.priority} PRIORITY</span><span className={`badge status-${selected.status.toLowerCase()}`}>{selected.status.replace('_', ' ')}</span></div>
                <dl><div><dt>Created</dt><dd>{date(selected.createdAt)}</dd></div><div><dt>Age</dt><dd>{ageLabel(selected.createdAt, now)}</dd></div><div><dt>Last updated</dt><dd>{date(selected.updatedAt)}</dd></div></dl>
                {selected.status !== 'RESOLVED' && now - new Date(selected.createdAt).getTime() >= 2 * 86400000
                  ? <div className="overdue-note">⚠ UNRESOLVED FOR 2+ DAYS · Follow up is recommended.</div>
                  : selected.status === 'OPEN' && now - new Date(selected.createdAt).getTime() > 86400000 && <div className="overdue-note">⚠ HIGH ATTENTION · This open ticket has waited over 24 hours.</div>}
                <label className="status-update">Update status<select value={selected.status} onChange={(event) => changeStatus(selected, event.target.value)}>{statuses.map((status) => <option key={status} value={status}>{status.replace('_', ' ')}</option>)}</select></label>
                <button className="delete-button" onClick={() => removeTicket(selected)}>Delete ticket</button>
              </div>}
          </section>
        </aside>
      </div>
      <footer><span>ticket<span className="brand-light">desk</span> <span className="footer-copy">· Support, made clear.</span></span><span>Connected to your workspace API</span></footer>
    </main>
  )
}

export default App
