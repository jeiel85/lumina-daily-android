import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { QuoteCard } from './QuoteCard';
import { ErrorBoundary } from './ErrorBoundary';
import { Header } from './Header';

describe('QuoteCard', () => {
  const mockQuote = {
    text: 'Test quote text',
    author: 'Test Author',
    explanation: 'Test explanation',
    theme: 'motivation',
    createdAt: new Date(),
  };

  const mockT = (key: string) => key;

  it('renders quote when quote is provided', () => {
    render(
      <QuoteCard
        quote={mockQuote}
        isLoading={false}
        isGeneratingCard={false}
        onGenerateCard={() => {}}
        onShare={() => {}}
        t={mockT}
      />
    );

    expect(screen.getByText(/Test quote text/)).toBeDefined();
    expect(screen.getByText(/Test Author/)).toBeDefined();
  });

  it('shows no quote message when quote is null', () => {
    render(
      <QuoteCard
        quote={null}
        isLoading={false}
        isGeneratingCard={false}
        onGenerateCard={() => {}}
        onShare={() => {}}
        t={mockT}
      />
    );

    expect(screen.getByText(/home.no_quote/)).toBeDefined();
  });

  it('calls onShare when share button is clicked', () => {
    const onShare = vi.fn();
    render(
      <QuoteCard
        quote={mockQuote}
        isLoading={false}
        isGeneratingCard={false}
        onGenerateCard={() => {}}
        onShare={onShare}
        t={mockT}
      />
    );

    const shareBtn = screen.getByText(/share.button/);
    shareBtn.click();

    expect(onShare).toHaveBeenCalled();
  });
});

describe('Header', () => {
  it('renders header with logo text', () => {
    render(<Header />);
    
    expect(screen.getByText('Lumina')).toBeDefined();
    expect(screen.getByText('Daily Wisdom')).toBeDefined();
  });

  it('calls onLogout when logout button is clicked', () => {
    const onLogout = vi.fn();
    
    render(<Header onLogout={onLogout} />);
    
    const logoutBtn = document.querySelector('button');
    logoutBtn?.click();
    
    expect(onLogout).toHaveBeenCalled();
  });
});

describe('ErrorBoundary', () => {
  it('renders children when no error', () => {
    const mockT = (key: string) => key;
    
    render(
      <ErrorBoundary t={mockT}>
        <div>Test Child</div>
      </ErrorBoundary>
    );
    
    expect(screen.getByText('Test Child')).toBeDefined();
  });

  it('shows error message when error occurs', () => {
    // Create a component that throws
    const BuggyComponent = () => {
      throw new Error('Test error');
    };
    
    const mockT = (key: string) => key;
    
    // ErrorBoundary should catch the error
    render(
      <ErrorBoundary t={mockT}>
        <BuggyComponent />
      </ErrorBoundary>
    );
    
    // Error boundary should show error message (title contains error)
    expect(screen.getByText(/common.error_boundary_title/)).toBeDefined();
  });

  it('section 변형은 그 영역만 안내로 바꾸고 형제 영역은 그대로 둔다', () => {
    const mockT = (key: string) => key;
    const BuggyComponent = () => {
      throw new Error('Test error');
    };
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {});

    render(
      <div>
        <div>Tab Bar</div>
        <ErrorBoundary t={mockT} variant="section" name="history">
          <BuggyComponent />
        </ErrorBoundary>
      </div>
    );

    expect(screen.getByText('Tab Bar')).toBeDefined();
    expect(screen.getByText('common.error_section_desc')).toBeDefined();
    spy.mockRestore();
  });

  it('section 변형의 다시 시도는 새로고침 없이 자식을 다시 그린다', () => {
    const mockT = (key: string) => key;
    let shouldThrow = true;
    const Flaky = () => {
      if (shouldThrow) throw new Error('transient');
      return <div>Recovered</div>;
    };
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {});

    render(
      <ErrorBoundary t={mockT} variant="section">
        <Flaky />
      </ErrorBoundary>
    );

    expect(screen.queryByText('Recovered')).toBeNull();
    shouldThrow = false;
    fireEvent.click(screen.getByText('common.error_boundary_retry'));
    expect(screen.getByText('Recovered')).toBeDefined();
    spy.mockRestore();
  });
});
