// 네트워크·Firestore 읽기 실패를 제한된 횟수의 지수 백오프로 재시도하는 도우미 (#246).
//
// 원칙
// - 재시도는 "일시적" 실패에만 한다(오프라인·타임아웃·서버 5xx·429 등). 권한 거부나
//   잘못된 요청은 몇 번을 다시 해도 같으므로 바로 실패시킨다.
// - Firestore 쓰기(addDoc 등)에는 쓰지 않는다. SDK가 쓰기를 자체 큐에 넣고 재전송하므로
//   여기서 다시 부르면 문서가 중복으로 생길 수 있다. 읽기와 HTTP GET 에만 쓴다.

export type ErrorKind = 'offline' | 'quota' | 'server' | 'unknown';

/** fetch 응답이 ok 가 아닐 때 상태 코드를 담아 던지는 에러. */
export class HttpError extends Error {
  readonly status: number;
  constructor(status: number, url: string) {
    super(`HTTP ${status} for ${url}`);
    this.name = 'HttpError';
    this.status = status;
  }
}

// Firestore(FirebaseError) 오류 코드 가운데 다시 시도할 만한 것.
// resource-exhausted(한도 초과)는 일일 할당량인 경우가 많아 몇 초 뒤 재시도로 풀리지 않으므로 제외.
const RETRYABLE_FIRESTORE_CODES = new Set(['unavailable', 'deadline-exceeded', 'aborted', 'internal']);

function errorCode(err: unknown): string | undefined {
  if (err && typeof err === 'object' && 'code' in err) {
    const code = (err as { code: unknown }).code;
    if (typeof code === 'string') return code.replace(/^firestore\//, '');
  }
  return undefined;
}

function isOffline(): boolean {
  return typeof navigator !== 'undefined' && navigator.onLine === false;
}

/** 다시 시도하면 성공할 가능성이 있는 일시적 실패인지 판단한다. */
export function isRetryableError(err: unknown): boolean {
  if (err instanceof HttpError) {
    return err.status === 408 || err.status === 429 || err.status >= 500;
  }
  // fetch 의 네트워크 실패(연결 끊김, DNS 실패 등)는 TypeError 로 온다.
  if (err instanceof TypeError) return true;
  const code = errorCode(err);
  if (code) return RETRYABLE_FIRESTORE_CODES.has(code);
  return false;
}

/** 사용자 안내 문구를 고르기 위해 오류를 네트워크 끊김 / 한도 초과 / 서버 오류로 나눈다. */
export function classifyError(err: unknown): ErrorKind {
  if (isOffline()) return 'offline';
  if (err instanceof HttpError) {
    if (err.status === 429) return 'quota';
    if (err.status >= 500) return 'server';
    return 'unknown';
  }
  if (err instanceof TypeError) return 'offline';
  const code = errorCode(err);
  if (code === 'resource-exhausted') return 'quota';
  if (code === 'unavailable' || code === 'deadline-exceeded') return 'offline';
  if (code === 'internal' || code === 'aborted' || code === 'unknown') return 'server';
  return 'unknown';
}

/** classifyError 결과에 대응하는 i18n 키. */
export function errorMessageKey(err: unknown): string {
  switch (classifyError(err)) {
    case 'offline':
      return 'common.error_offline';
    case 'quota':
      return 'common.error_quota';
    case 'server':
      return 'common.error_server';
    default:
      return 'common.error';
  }
}

export interface RetryOptions {
  /** 첫 시도 뒤 추가로 다시 시도할 최대 횟수. 기본 3. */
  retries?: number;
  /** 첫 재시도 전 대기(ms). 이후 2배씩 늘어난다. 기본 500. */
  baseDelayMs?: number;
  /** 한 번 대기의 상한(ms). 기본 4000. */
  maxDelayMs?: number;
  /** 재시도 대상 판단. 기본 isRetryableError. */
  shouldRetry?: (err: unknown, attempt: number) => boolean;
  /** 테스트에서 대기를 바꿔 끼우기 위한 훅. */
  sleep?: (ms: number) => Promise<void>;
  /** 0~1 사이 값을 돌려주는 난수원. 지터 계산용(테스트에서 고정). */
  random?: () => number;
}

const defaultSleep = (ms: number) => new Promise<void>((resolve) => setTimeout(resolve, ms));

/**
 * attempt 번째 재시도(1부터) 전에 기다릴 시간.
 * base * 2^(attempt-1) 을 상한으로 자른 뒤, 50~100% 사이로 흔들어(지터) 여러 기기가
 * 동시에 몰리지 않게 한다.
 */
export function backoffDelay(attempt: number, baseDelayMs: number, maxDelayMs: number, random: () => number = Math.random): number {
  const exp = Math.min(maxDelayMs, baseDelayMs * 2 ** (attempt - 1));
  return Math.round(exp / 2 + random() * (exp / 2));
}

/** fn 을 실행하고, 일시적 실패면 지수 백오프로 최대 retries 번 다시 시도한다. 끝내 실패하면 마지막 에러를 던진다. */
export async function withRetry<T>(fn: () => Promise<T>, options: RetryOptions = {}): Promise<T> {
  const {
    retries = 3,
    baseDelayMs = 500,
    maxDelayMs = 4000,
    shouldRetry = isRetryableError,
    sleep = defaultSleep,
    random = Math.random,
  } = options;

  let attempt = 0;
  for (;;) {
    try {
      return await fn();
    } catch (err) {
      attempt += 1;
      if (attempt > retries || !shouldRetry(err, attempt)) throw err;
      await sleep(backoffDelay(attempt, baseDelayMs, maxDelayMs, random));
    }
  }
}

/** ok 가 아닌 응답을 HttpError 로 바꿔 던지는 fetch. 재시도 판단에 상태 코드를 쓰기 위함. */
export async function fetchOk(input: string, init?: RequestInit): Promise<Response> {
  const res = await fetch(input, init);
  if (!res.ok) throw new HttpError(res.status, input);
  return res;
}

/** GET 등 멱등 요청 전용. 일시적 실패를 지수 백오프로 재시도한다. */
export function fetchWithRetry(input: string, init?: RequestInit, options?: RetryOptions): Promise<Response> {
  return withRetry(() => fetchOk(input, init), options);
}
