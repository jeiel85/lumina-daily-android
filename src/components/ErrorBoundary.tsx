import React, { Component, ReactNode } from 'react';
import { AlertCircle } from 'lucide-react';

interface ErrorBoundaryProps {
  children: ReactNode;
  t: any;
  /**
   * 'screen'(기본): 앱 전체를 감싸는 최후 방어선. 전체 화면 안내 + 앱 새로고침.
   * 'section': 탭(홈/기록/설정) 하나를 감싼다. 그 영역만 안내로 바꾸고 나머지 화면(탭 바 등)은
   * 그대로 둔다. 다시 시도는 새로고침 없이 그 영역만 다시 그린다.
   */
  variant?: 'screen' | 'section';
  /** 에러 화면 식별용(테스트·로그). */
  name?: string;
}

interface ErrorBoundaryState {
  hasError: boolean;
  error: any;
}

export class ErrorBoundary extends Component<ErrorBoundaryProps, ErrorBoundaryState> {
  constructor(props: ErrorBoundaryProps) {
    super(props);
    this.state = { hasError: false, error: null };
  }

  static getDerivedStateFromError(error: any) {
    return { hasError: true, error };
  }

  componentDidCatch(error: any, errorInfo: any) {
    console.error(`ErrorBoundary${this.props.name ? `(${this.props.name})` : ''} caught an error`, error, errorInfo);
  }

  private handleSectionRetry = () => {
    this.setState({ hasError: false, error: null });
  };

  render() {
    if (this.state.hasError) {
      if (this.props.variant === 'section') {
        return (
          <div role="alert" className="bg-white dark:bg-neutral-900 rounded-3xl border border-neutral-100 dark:border-neutral-800 p-8 text-center">
            <div className="w-14 h-14 bg-red-50 dark:bg-red-900/20 rounded-2xl flex items-center justify-center mx-auto mb-4">
              <AlertCircle className="w-7 h-7 text-red-600 dark:text-red-400" />
            </div>
            <h2 className="text-lg font-bold text-neutral-900 dark:text-neutral-100 mb-1">{this.props.t('common.error_boundary_title')}</h2>
            <p className="text-sm text-neutral-500 dark:text-neutral-400 mb-6">{this.props.t('common.error_section_desc')}</p>
            <button
              onClick={this.handleSectionRetry}
              className="w-full py-3 px-6 bg-indigo-600 text-white rounded-2xl font-semibold hover:bg-indigo-700 transition-colors"
            >
              {this.props.t('common.error_boundary_retry')}
            </button>
          </div>
        );
      }

      return (
        <div role="alert" className="flex flex-col items-center justify-center min-h-screen bg-neutral-50 p-6 text-center">
          <div className="max-w-md w-full bg-white rounded-3xl shadow-xl p-8 border border-neutral-100">
            <div className="w-20 h-20 bg-red-50 rounded-2xl flex items-center justify-center mx-auto mb-6">
              <AlertCircle className="w-10 h-10 text-red-600" />
            </div>
            <h1 className="text-2xl font-bold text-neutral-900 mb-2">{this.props.t('common.error_boundary_title')}</h1>
            <p className="text-neutral-500 mb-8">{this.props.t('common.error_boundary_desc')}</p>
            <button
              onClick={() => window.location.reload()}
              className="w-full py-4 px-6 bg-indigo-600 text-white rounded-2xl font-semibold hover:bg-indigo-700 transition-colors shadow-lg shadow-indigo-200"
            >
              {this.props.t('common.error_boundary_retry')}
            </button>
          </div>
        </div>
      );
    }

    return this.props.children;
  }
}
