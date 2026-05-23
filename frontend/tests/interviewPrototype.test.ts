import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { formatFileSize, formatInterviewTime } from '../src/utils/interviewPrototype.ts'

describe('interview prototype formatting', () => {
  it('formats elapsed interview seconds as mm:ss', () => {
    assert.equal(formatInterviewTime(0), '00:00')
    assert.equal(formatInterviewTime(75), '01:15')
    assert.equal(formatInterviewTime(605), '10:05')
  })

  it('formats uploaded file sizes in megabytes', () => {
    assert.equal(formatFileSize(1024 * 1024), '1.00 MB')
    assert.equal(formatFileSize(1572864), '1.50 MB')
  })
})
