import api from './index'

export function getStats() {
  return api.get('/home/stats')
}

export function getAnnouncement() {
  return api.get('/home/announcement')
}

export function getRandomProblem() {
  return api.get('/home/random')
}

export function getHotProblems() {
  return api.get('/home/hot-problems')
}
