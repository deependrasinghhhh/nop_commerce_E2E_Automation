-- TC-DB-002. Supply the confirmed order number and unique billing email as parameters.
SELECT o.Id, o.OrderGuid, o.CustomerId, o.OrderTotal, o.OrderStatusId, o.PaymentStatusId,
       o.PaymentMethodSystemName, o.ShippingMethod, o.OrderShippingInclTax,
       oi.ProductId, oi.Quantity, oi.UnitPriceInclTax, oi.PriceInclTax
FROM [Order] o
JOIN OrderItem oi ON o.Id = oi.OrderId
JOIN Address a ON a.Id = o.BillingAddressId
WHERE o.Id = :orderId AND a.Email = :email AND o.Deleted = 0;
