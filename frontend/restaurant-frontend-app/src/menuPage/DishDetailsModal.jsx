import Modal from "../modal";
import close from "../bookTablePage/icons/close.svg";

const DishDetailsModal = ({ dish, isOpen, onClose }) => {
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
          <span>Strawberries, spinach, mint leaves, feta or goat cheese, walnuts, balsamic glaze, poppy seeds.</span>

          <span>
            <span className='text-body-bold'>Protein: </span>
            <span>~18-20g</span>
          </span>

          <span>
            <span className='text-body-bold'>Fats: </span>
            <span>33-35g (mostly healthy fats)</span>
          </span>

          <span>
            <span className='text-body-bold'>Carbohydrates: </span>
            <span>30-35g</span>
          </span>

          <span>
            <span className='text-body-bold'>Vitamins and minerals: </span>
            <span>Vitamin C, Vitamin A, calcium, and iron.</span>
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
