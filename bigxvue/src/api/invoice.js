import request from './request'

export function getInvoicePage(params) {
  return request.get('/api/invoice/page', { params })
}

export function getInvoiceById(id) {
  return request.get('/api/invoice/' + id)
}

export function createInvoice(data) {
  return request.post('/api/invoice', data)
}

export function updateInvoice(data) {
  return request.put('/api/invoice', data)
}

export function deleteInvoice(id) {
  return request.delete('/api/invoice/' + id)
}

export function confirmInvoice(id) {
  return request.post('/api/invoice/' + id + '/confirm')
}

export function cancelInvoice(id) {
  return request.post('/api/invoice/' + id + '/cancel')
}