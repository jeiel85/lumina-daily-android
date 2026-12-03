import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  HttpError,
  backoffDelay,
  classifyError,
  errorMessageKey,
  fetchWithRetry,
  isRetryableError,
  withRetry,
} from './retry';

const firestoreError = (code: string) => Object.assign(new Error(code), { code });

describe('isRetryableError', () => {
  it('일시적 Firestore 오류는 재시도 대상', () => {
    for (const code of ['unavailable', 'deadline-exceeded', 'aborted', 'internal']) {
      expect(isRetryableError(firestoreError(code))).toBe(true);
    }
  });

  it('권한 거부·한도 초과·잘못된 요청은 재시도하지 않음', () => {
    for (const code of ['permission-denied', 'resource-exhausted', 'invalid-argument', 'not-found', 'unauthenticated']) {
      expect(isRetryableError(firestoreError(code))).toBe(false);
    }
  });

  it('HTTP 5xx·408·429 와 fetch 네트워크 실패(TypeError)는 재시도, 4xx 는 아님', () => {
    expect(isRetryableError(new HttpError(503, 'u'))).toBe(true);
    expect(isRetryableError(new HttpError(500, 'u'))).toBe(true);
    expect(isRetryableError(new HttpError(429, 'u'))).toBe(true);
    expect(isRetryableError(new HttpError(408, 'u'))).toBe(true);
    expect(isRetryableError(new HttpError(404, 'u'))).toBe(false);
    expect(isRetryableError(new TypeError('Failed to fetch'))).toBe(true);
    expect(isRetryableError(new Error('boom'))).toBe(false);
  });
});

describe('backoffDelay', () => {
  it('2배씩 늘고 상한에서 멈추며, 지터는 50~100% 범위', () => {
    const max = () => 1; // 지터 상한
    expect(backoffDelay(1, 500, 4000, max)).toBe(500);
    expect(backoffDelay(2, 500, 4000, max)).toBe(1000);
    expect(backoffDelay(3, 500, 4000, max)).toBe(2000);
    expect(backoffDelay(4, 500, 4000, max)).toBe(4000);
    expect(backoffDelay(10, 500, 4000, max)).toBe(4000);
    expect(backoffDelay(2, 500, 4000, () => 0)).toBe(500);
  });
});

describe('withRetry', () => {
  const noJitter = () => 1;

  it('첫 시도에 성공하면 재시도·대기 없이 값을 돌려줌', async () => {
    const fn = vi.fn().mockResolvedValue('ok');
    const sleep = vi.fn().mockResolvedValue(undefined);
    await expect(withRetry(fn, { sleep })).resolves.toBe('ok');
    expect(fn).toHaveBeenCalledTimes(1);
    expect(sleep).not.toHaveBeenCalled();
  });

  it('일시적 실패 뒤 성공하면 그 값을 돌려주고, 대기는 지수적으로 늘어남', async () => {
    const fn = vi
      .fn()
      .mockRejectedValueOnce(firestoreError('unavailable'))
      .mockRejectedValueOnce(firestoreError('unavailable'))
      .mockResolvedValue('ok');
    const sleep = vi.fn().mockResolvedValue(undefined);
    await expect(withRetry(fn, { sleep, random: noJitter })).resolves.toBe('ok');
    expect(fn).toHaveBeenCalledTimes(3);
    expect(sleep.mock.calls.map((c) => c[0])).toEqual([500, 1000]);
  });

  it('계속 실패하면 최대 3회까지만 재시도(총 4회 호출) 후 마지막 에러를 던짐', async () => {
    const last = firestoreError('deadline-exceeded');
    const fn = vi
      .fn()
      .mockRejectedValueOnce(firestoreError('unavailable'))
      .mockRejectedValueOnce(firestoreError('unavailable'))
      .mockRejectedValueOnce(firestoreError('unavailable'))
      .mockRejectedValueOnce(last);
    const sleep = vi.fn().mockResolvedValue(undefined);
    await expect(withRetry(fn, { sleep, random: noJitter })).rejects.toBe(last);
    expect(fn).toHaveBeenCalledTimes(4);
    expect(sleep.mock.calls.map((c) => c[0])).toEqual([500, 1000, 2000]);
  });

  it('재시도 대상이 아닌 에러는 즉시 던짐', async () => {
    const err = firestoreError('permission-denied');
    const fn = vi.fn().mockRejectedValue(err);
    const sleep = vi.fn().mockResolvedValue(undefined);
    await expect(withRetry(fn, { sleep })).rejects.toBe(err);
    expect(fn).toHaveBeenCalledTimes(1);
    expect(sleep).not.toHaveBeenCalled();
  });

  it('retries 옵션으로 횟수를 바꿀 수 있음', async () => {
    const fn = vi.fn().mockRejectedValue(new TypeError('Failed to fetch'));
    const sleep = vi.fn().mockResolvedValue(undefined);
    await expect(withRetry(fn, { retries: 1, sleep })).rejects.toBeInstanceOf(TypeError);
    expect(fn).toHaveBeenCalledTimes(2);
  });

  it('실제 타이머로도 백오프 시간만큼 기다린 뒤 재시도', async () => {
    vi.useFakeTimers();
    try {
      const fn = vi.fn().mockRejectedValueOnce(new HttpError(503, 'u')).mockResolvedValue('ok');
      const p = withRetry(fn, { random: noJitter });
      await vi.advanceTimersByTimeAsync(499);
      expect(fn).toHaveBeenCalledTimes(1);
      await vi.advanceTimersByTimeAsync(1);
      await expect(p).resolves.toBe('ok');
      expect(fn).toHaveBeenCalledTimes(2);
    } finally {
      vi.useRealTimers();
    }
  });
});

describe('fetchWithRetry', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('5xx 응답을 재시도하고 성공 응답을 돌려줌', async () => {
    const ok = new Response('img', { status: 200 });
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(new Response('', { status: 503 }))
      .mockResolvedValueOnce(ok);
    vi.stubGlobal('fetch', fetchMock);
    const sleep = vi.fn().mockResolvedValue(undefined);
    await expect(fetchWithRetry('https://example.test/a', undefined, { sleep })).resolves.toBe(ok);
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('404 는 재시도하지 않고 HttpError 로 실패', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response('', { status: 404 }));
    vi.stubGlobal('fetch', fetchMock);
    const sleep = vi.fn().mockResolvedValue(undefined);
    const p = fetchWithRetry('https://example.test/a', undefined, { sleep });
    await expect(p).rejects.toBeInstanceOf(HttpError);
    await expect(p).rejects.toMatchObject({ status: 404 });
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });
});

describe('classifyError / errorMessageKey', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('오프라인이면 원인과 무관하게 네트워크 끊김으로 분류', () => {
    vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(false);
    expect(classifyError(firestoreError('permission-denied'))).toBe('offline');
    expect(errorMessageKey(new Error('x'))).toBe('common.error_offline');
  });

  it('온라인일 때 네트워크 끊김 / 한도 초과 / 서버 오류를 구분', () => {
    vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(true);
    expect(classifyError(new TypeError('Failed to fetch'))).toBe('offline');
    expect(classifyError(firestoreError('unavailable'))).toBe('offline');
    expect(classifyError(firestoreError('resource-exhausted'))).toBe('quota');
    expect(classifyError(new HttpError(429, 'u'))).toBe('quota');
    expect(classifyError(new HttpError(502, 'u'))).toBe('server');
    expect(classifyError(firestoreError('internal'))).toBe('server');
    expect(classifyError(firestoreError('permission-denied'))).toBe('unknown');
    expect(errorMessageKey(firestoreError('resource-exhausted'))).toBe('common.error_quota');
    expect(errorMessageKey(new HttpError(500, 'u'))).toBe('common.error_server');
    expect(errorMessageKey(new Error('x'))).toBe('common.error');
  });
});
