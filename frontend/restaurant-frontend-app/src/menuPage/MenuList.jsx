import DishCard from "../homepage/DishCard";
import ListLoader from "./ListLoader";
import { useMenu } from "./api";

const MenuList = ({ queryParams }) => {
  const {data, isLoading, isError} = useMenu(queryParams);

  if (isLoading) {
    return <ListLoader height='min-h-[304px]' />;
  }

  if (isError) {
    return <p className='text-body-bold'>Error loading dishes.</p>;
  }

  return (
    <div className='grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-8'>
      {data?.map((dish, index) => <DishCard index={index} dish={dish} key={dish.id} clickable={true}/>)}
    </div>
  );
};

export default MenuList;
