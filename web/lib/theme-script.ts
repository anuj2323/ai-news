/** Runs before the page paints, so there's no flash of the wrong theme. */
export const themeScript = `(function(){try{var t=localStorage.getItem('ainews:theme');var d=t?t==='dark':window.matchMedia('(prefers-color-scheme: dark)').matches;if(d)document.documentElement.classList.add('dark');}catch(e){}})();`;
