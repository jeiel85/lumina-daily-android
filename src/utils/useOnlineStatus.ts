import { useEffect, useState } from 'react';

/**
 * navigator.onLine 과 online/offline 이벤트로 네트워크 연결 상태를 돌려준다 (#246).
 * 오늘의 명언은 앱에 들어 있는 로컬 풀에서 고르므로 오프라인이어도 보이고, 이 값은
 * 기록 동기화·카드 이미지처럼 네트워크가 필요한 기능이 늦어질 수 있음을 알리는 데 쓴다.
 */
export function useOnlineStatus(): boolean {
  const [isOnline, setIsOnline] = useState(() => (typeof navigator === 'undefined' ? true : navigator.onLine !== false));

  useEffect(() => {
    const update = () => setIsOnline(navigator.onLine !== false);
    window.addEventListener('online', update);
    window.addEventListener('offline', update);
    return () => {
      window.removeEventListener('online', update);
      window.removeEventListener('offline', update);
    };
  }, []);

  return isOnline;
}
