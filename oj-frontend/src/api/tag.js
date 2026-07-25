import api from './index'

export function listTags() {
  return api.get('/tag/list')
}

export function listTagsFlat() {
  return api.get('/tag/all')
}
