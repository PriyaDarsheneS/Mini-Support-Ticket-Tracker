import axios from 'axios'

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || 'http://localhost:8080/api',
  headers: { 'Content-Type': 'application/json' },
  timeout: 10000,
})

export const getTickets = (status) => api.get('/tickets', { params: status ? { status } : {} })
export const getDashboardStatistics = () => api.get('/tickets/stats')
export const createTicket = (ticket) => api.post('/tickets', ticket)
export const updateTicketStatus = (id, status, version) => api.patch(`/tickets/${id}`, { status, version })
export const deleteTicket = (id) => api.delete(`/tickets/${id}`)
export const errorMessage = (error) => error.response?.data?.message || error.message || 'Something went wrong.'
