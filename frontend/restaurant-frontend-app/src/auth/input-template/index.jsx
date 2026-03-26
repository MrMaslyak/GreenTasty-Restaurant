import { forwardRef, useState } from 'react';
import HelperText from './HelperText';
import oneEye from './openEye.svg';
import closedEye from './closedEye.svg';

const InputTemplate = forwardRef(({
  isWaiterForm = false,
  label,
  placeholder,
  error,
  strength,
  isValid,
  helperText,
  isPrimaryPassword,
  type,
  dropdownContent,
  ...rest
}, ref) => {
  const [showPassword, setShowPassword] = useState(false);
  const inputType = type === 'password' && showPassword ? 'text' : type;

  return (
    <div className="flex flex-col w-full gap-2">

      {/* Label & Strength Indicator */}
      <div className="flex justify-between items-center w-full">
        <label className="text-body-bold text-neutral-900">{label}</label>

        {isPrimaryPassword && strength && (
          <div className={`flex items-center gap-1.5 text-caption ${strength.color}`}>
            <span className={`w-2 h-2 rounded-full shrink-0 ${strength.dot}`}/>
            {strength.label}
          </div>
        )}
      </div>

      {/* Input Box & Icon */}
      <div className="relative w-full">
        <input
          {...rest}
          ref={ref}
          type={inputType}
          placeholder={placeholder}
          className={`text-body w-full py-3 pl-4 pr-12 border rounded-lg outline-none placeholder-neutral-400 transition-all
            ${error
            ? 'border-red-400'
            : isValid
              ? 'border-green-200 focus:ring-4 focus:ring-green-100'
              : 'border-neutral-200 hover:shadow-green-blur'}
          `}
        />

        {type === 'password' && (isValid || error) && (
          <button
            type="button"
            onClick={() => setShowPassword((prev) => !prev)}
            className="absolute right-4 top-1/2 -translate-y-1/2 cursor-pointer focus:outline-none flex items-center justify-center"
          >
            <img src={showPassword ? oneEye : closedEye} alt={showPassword ? "Hide password" : "Show password"}/>
          </button>
        )}

        {dropdownContent && (
          <div className="absolute top-[calc(100%+4px)] left-0 w-full z-50">
            {dropdownContent}
          </div>
        )}
      </div>

      {/* Helper Text / Validation List */}
      <div className={`text-caption ${!isWaiterForm ? 'min-h-[33px]' : ''}`}>
        <HelperText error={error} isValid={isValid} helperText={helperText}/>
      </div>

    </div>
  );
});

InputTemplate.displayName = 'InputTemplate';

export default InputTemplate;
