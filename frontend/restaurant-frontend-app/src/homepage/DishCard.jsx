import { useState } from "react";
import DishDetailsModal from "../menuPage/DishDetailsModal";

const DishCard = ({ dish, clickable, index }) => {
  const isUnavailable = !dish.isOnStop === false;
  const Component = clickable ? 'button' : 'div';
  const [detailsModalOpen, setDetailsModalOpen] = useState(false);

  return (
    <>
      <Component
        onClick={() => {
          setDetailsModalOpen(true)
        }}
        disabled={isUnavailable ? true : undefined}
        className={`opacity-0 animate-fade-in-up flex flex-col justify-center p-6 w-full max-w-[316px] justify-self-center bg-neutral-0 shadow-neutral-card rounded-[24px] relative text-left ${
          isUnavailable ? 'pointer-events-none' : ''
        } ${clickable && !isUnavailable ? 'cursor-pointer hover:shadow-green-blur transition-shadow' : ''}`}
        style={{ animationDelay: `${index * 150}ms` }}
      >
        {isUnavailable && (
          <span className="absolute top-6 right-6 bg-red-100 text-caption px-1 rounded-[8px] z-100">
            On Stop
          </span>
        )}

        <div className={`flex flex-col gap-4 ${isUnavailable ? 'opacity-50' : ''}`}>
          <div className="w-[196px] h-[196px] self-center rounded-full overflow-hidden shrink-0 shadow-neutral-card">
            <img
              src={dish.imageUrl}
              alt={dish.name}
              className="w-full h-full object-cover scale-[1.07]"
            />
          </div>

          <div className='flex flex-col gap-1 w-full'>
            <p className='text-body-bold text-neutral-900'>{dish.name}</p>
            <div className='flex justify-between'>
              <span className='text-caption text-neutral-900'>{parseInt(dish.price)} $</span>
              <span className='text-caption text-neutral-900'>{parseInt(dish.weight)} g</span>
            </div>
          </div>
        </div>
      </Component>

      {clickable && !isUnavailable && <DishDetailsModal dishId={dish.id} isOpen={detailsModalOpen} onClose={() => setDetailsModalOpen(false)}/>}
    </>
  );
};

export default DishCard;
