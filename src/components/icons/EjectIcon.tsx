import React from 'react';

export function EjectIcon({ className }: { className?: string }) {
  return (
    <svg
      viewBox="0 0 16 16"
      fill="currentColor"
      className={className}
      aria-hidden="true"
    >
      <path d="M8 2.5L2.5 9.5h11L8 2.5zM2.5 11.5h11v2h-11v-2z" />
    </svg>
  );
}
