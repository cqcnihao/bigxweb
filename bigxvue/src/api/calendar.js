import request from './request'

/** 地区选项（多地区日历预留，当前仅全国） */
export const REGIONS = [{ value: 'CN', label: '全国 (CN)' },{ value: 'CN-HK', label: '香港 (CN-HK)' },{ value: 'EN', label: '英国 (EN)' }]

/** 月视图：该地区该月逐日类型 */
export function getMonthCalendar(year, month, region) {
  return request.get('/auth/calendar/month', { params: { year, month, region } })
}

/** 节假日/调休定义列表 */
export function listHolidays(year, region) {
  return request.get('/auth/calendar/holiday/list', { params: { year, region } })
}

/** 新增节假日（holidayType: 1-法定放假 2-调休上班） */
export function addHoliday(data) {
  return request.post('/auth/calendar/holiday', data)
}

/** 修改节假日/调休定义（旧区间重置，新区间重新标注） */
export function updateHoliday(id, data) {
  return request.put(`/auth/calendar/holiday/${id}`, data)
}

/** 删除节假日/调休并重置区间日历 */
export function deleteHoliday(id) {
  return request.delete(`/auth/calendar/holiday/${id}`)
}

/** 初始化年度基础日历（幂等，按地区） */
export function initYearCalendar(year, region) {
  return request.post(`/auth/calendar/init/${year}`, null, { params: { region } })
}
