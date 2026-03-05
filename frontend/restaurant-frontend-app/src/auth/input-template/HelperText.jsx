const HelperText = ({ error, isValid, helperText }) => {
  if (!helperText && !error) return null;

  const textColor = error ? 'text-red-400' : isValid ? 'text-green-200' : 'text-neutral-400';
  const dotColor = error ? 'bg-red-400' : isValid ? 'bg-green-200' : 'bg-neutral-400';

  if (Array.isArray(helperText)) {
    return (
      <ul className="flex flex-col list-none p-0">
        {helperText.map((item, index) => {
          const isObj = typeof item === 'object';
          const text = isObj ? item.text : item;

          const itemTextColor = isObj
            ? (item.isValid ? 'text-green-200' : (error ? 'text-red-400' : 'text-neutral-400'))
            : textColor;

          return (
            <li key={index} className={`flex items-center gap-2 text-caption ${itemTextColor}`}>
              <span className={`w-2 h-2 rounded-full shrink-0 ${isObj && item.isValid ? 'bg-green-200' : dotColor}`} />
              {text}
            </li>
          );
        })}
      </ul>
    );
  }

  const textToShow = (error && error.message) ? error.message : helperText;
  return <span className={textColor}>{textToShow}</span>;
};

export default HelperText;
