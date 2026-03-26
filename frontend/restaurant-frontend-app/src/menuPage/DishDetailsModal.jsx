import Modal from "../modal";
import close from "../bookTablePage/icons/close.svg";
import { useDishDetails } from "./api";
import ListLoader from "./ListLoader";

const DishDetailsModal = ({ dishId, isOpen, onClose }) => {
  const { data: dish, isLoading, isError } = useDishDetails(dishId, isOpen);

  if (isLoading || !dish) {
    return (
      <Modal isOpen={isOpen} onClose={onClose}>
        <div className='w-[496px] h-[682px] p-6 flex flex-col gap-6 items-center justify-center'>
          <ListLoader/>
        </div>
      </Modal>
    );
  }

  if (isError) {
    return (
      <Modal isOpen={isOpen} onClose={onClose}>
        <div className='w-[496px] p-6 flex flex-col gap-6 items-center justify-center'>
          <h3 className='text-red-500'>Failed to load dish details</h3>
          <button
            onClick={onClose}
            className="bg-green-200 w-full h-[56px] text-neutral-0 py-2 px-4 rounded-lg hover:bg-green-300 flex items-center justify-center text-button">
            Close
          </button>
        </div>
      </Modal>
    );
  }

  return (
    <Modal isOpen={isOpen} onClose={onClose}>
      <div className='w-[496px] p-6 flex flex-col gap-6 relative'>
        <div className="w-[294px] h-[294px] self-center rounded-full overflow-hidden shrink-0 shadow-neutral-card">
          <img
            src={dish.imageUrl}
            alt={dish.name}
            className="w-full h-full object-cover scale-[1.4]"
          />
        </div>

        <h3 className='text-h3 w-full'>{dish.name}</h3>

        <div className='flex flex-col gap-3 text-body'>
          <span>{dish.description}.</span>

          <span>
            <span className='text-body-bold'>Calories: </span>
            <span>~{dish.calories} kcal</span>
          </span>

          <div className='flex flex-col'>
            <span>
              <span className='text-body-bold'>Protein: </span>
              <span>~{dish.protein}g</span>
            </span>

            <span>
              <span className='text-body-bold'>Fats: </span>
              <span>{dish.fats}g (mostly healthy fats)</span>
            </span>

            <span>
              <span className='text-body-bold'>Carbohydrates: </span>
              <span>{dish.carbohydrates}g</span>
            </span>
          </div>

          <span>
            <span className='text-body-bold'>Vitamins and minerals: </span>
            <span>{dish.vitamins}.</span>
          </span>
        </div>

        <div className='flex items-center justify-between w-full'>
          <h3 className='text-h3'>{parseInt(dish.price)} $</h3>
          <h3 className='text-h3'>{parseInt(dish.weight)} g</h3>
        </div>

        <button onClick={onClose} className='absolute top-6 right-6'>
          <img src={close} alt="Close Button"/>
        </button>
      </div>
    </Modal>
  );
};

export default DishDetailsModal;
