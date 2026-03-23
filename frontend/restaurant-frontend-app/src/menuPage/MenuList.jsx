import DishCard from "../homepage/DishCard";
import ListLoader from "./ListLoader";
import { usePopularDishes } from "../homepage/api";

const MenuList = () => {
  const exampleDish1 = {
    "id": "dish-002",
    "name": "Grilled Salmon",
    "price": 28.0,
    "weight": 430,
    "imageUrl": "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_2.png",
    "available": false,
  };

  const exampleDish2 = {
    "id": "dish-007",
    "name": "Bruschetta with Tomato & Basil",
    "price": 10.0,
    "weight": 180,
    "imageUrl": "https://tm5-team-5-images-bucket-dev.s3.eu-north-1.amazonaws.com/dishes/dish_7.png",
    "available": true,
  }

  // const {data, isLoading, isError} = usePopularDishes();
  //
  // if (isLoading) {
  //   return <ListLoader height='min-h-[304px]' />;
  // }
  //
  // if (isError) {
  //   return <p className='text-body-bold'>Error loading dishes.</p>;
  // }

  return (
    <div className='grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-8'>
      {Array.from({ length: 8 }).map((_, index) => (
        <DishCard
          dish={(index % 2)* index % Math.pow(index,2) > 0 ? exampleDish1 : exampleDish2}
          key={index}
          clickable={true}
        />
      ))}

      {/*{data?.map(dish => <DishCard dish={dish} key={dish.id} />)}*/}
    </div>
  );
};

export default MenuList;
