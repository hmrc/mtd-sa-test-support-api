/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createTestCisDeductions

import api.models.domain.{Nino, TaxYear}
import api.models.errors.*
import api.models.utils.JsonErrorValidators
import api.utils.UnitSpec
import play.api.libs.json.*
import v1.createTestCisDeductions.fixture.CreateTestCisDeductionsFixture.{mtdRequestBodyJson, requestBodyModel}
import v1.createTestCisDeductions.model.request.CreateTestCisDeductionsRequestData

import java.time.LocalDate

class CreateTestCisDeductionsValidatorSpec extends UnitSpec with JsonErrorValidators {

  private implicit val correlationId: String = "1234"

  private val nino: String    = "AA123456A"
  private val taxYear: String = "2026-27"

  private val periods: Seq[JsObject] = (mtdRequestBodyJson \ "periodData").as[Seq[JsObject]]

  private def withPeriods(values: Seq[JsObject]): JsValue =
    mtdRequestBodyJson.updateArrayOrObjectField("/periodData", Json.toJson(values))

  private def validate(nino: String = nino, taxYear: String = taxYear, body: JsValue = mtdRequestBodyJson) = new CreateTestCisDeductionsValidator(
    nino = nino,
    taxYear = taxYear,
    body = body
  ).validateAndWrapResult()

  "CreateTestCisDeductionsValidator" should {
    "return the parsed object" when {
      "a valid request is supplied" in {
        validate() shouldBe Right(CreateTestCisDeductionsRequestData(Nino(nino), TaxYear.fromMtd(taxYear), requestBodyModel))
      }

      "all twelve monthly periods including the tax year boundaries are supplied" in {
        val monthlyPeriods = (0 until 12).map { month =>
          val from = LocalDate.of(2026, 4, 6).plusMonths(month)
          periods.head ++ Json.obj("deductionFromDate" -> from.toString, "deductionToDate" -> from.plusMonths(1).minusDays(1).toString)
        }

        validate(body = withPeriods(monthlyPeriods)).isRight shouldBe true
      }

      Seq("deductionAmount", "grossAmountPaid").foreach { field =>
        s"only $field is supplied with a zero amount" in {
          val period = (periods.head - "deductionAmount" - "grossAmountPaid" - "costOfMaterials") ++ Json.obj(field -> 0)

          validate(body = withPeriods(Seq(period))).isRight shouldBe true
        }
      }

      "amounts are at the maximum permitted value" in {
        val period = periods.head ++ Json.obj(
          "deductionAmount" -> BigDecimal("99999999999.99"),
          "costOfMaterials" -> BigDecimal("99999999999.99"),
          "grossAmountPaid" -> BigDecimal("99999999999.99")
        )

        validate(body = withPeriods(Seq(period))).isRight shouldBe true
      }
    }

    "return NinoFormatError" when {
      "an invalid nino is supplied" in {
        validate(nino = "AA1234") shouldBe Left(ErrorWrapper(correlationId, NinoFormatError))
      }
    }

    "return TaxYearFormatError" when {
      "an invalid tax year is supplied" in {
        validate(taxYear = "202627") shouldBe Left(ErrorWrapper(correlationId, TaxYearFormatError))
      }
    }

    "return RuleTaxYearRangeInvalidError" when {
      "an invalid tax year range is supplied" in {
        validate(taxYear = "2026-28") shouldBe Left(
          ErrorWrapper(correlationId, RuleTaxYearRangeInvalidError.copy(message = "A tax year range of one year is required")))
      }
    }

    "return RuleTaxYearNotSupportedError" when {
      "a tax year before 2026-27 is supplied" in {
        validate(taxYear = "2025-26") shouldBe Left(ErrorWrapper(correlationId, RuleTaxYearNotSupportedError))
      }
    }

    "return RuleIncorrectOrEmptyBodyError" when {
      "an empty body is supplied" in {
        validate(body = JsObject.empty) shouldBe Left(ErrorWrapper(correlationId, RuleIncorrectOrEmptyBodyError))
      }

      "an empty periodData array is supplied" in {
        val invalidJson: JsValue = withPeriods(Seq.empty)

        validate(body = invalidJson) shouldBe Left(
          ErrorWrapper(correlationId, RuleIncorrectOrEmptyBodyError.withPath("/periodData"))
        )
      }

      "more than twelve periods are supplied" in {
        val invalidJson = withPeriods(periods ++ Seq.fill(11)(periods.head))
        val error       = validate(body = invalidJson).left.value

        (error.errors.getOrElse(Seq(error.error))) should contain(RuleIncorrectOrEmptyBodyError.withPath("/periodData"))
      }

      "an unexpected period field is supplied" in {
        val invalidJson = mtdRequestBodyJson.updateArrayOrObjectField("/periodData/0/unexpected", JsString("value"))

        validate(body = invalidJson) shouldBe Left(
          ErrorWrapper(correlationId, RuleIncorrectOrEmptyBodyError.withPath("/periodData/0/unexpected"))
        )
      }

      mtdRequestBodyJson.collectPaths().foreach { path =>
        s"an incorrect type is supplied for field: $path" in {
          val invalidJson = mtdRequestBodyJson.updateArrayOrObjectField(path, JsBoolean(true))

          validate(body = invalidJson) shouldBe Left(ErrorWrapper(correlationId, RuleIncorrectOrEmptyBodyError.withPath(path)))
        }
      }
    }

    "return ContractorNameFormatError" when {
      Seq("", "   ", "a" * 106).foreach { value =>
        s"the contractor name is invalid: '$value'" in {
          validate(body = mtdRequestBodyJson.updateArrayOrObjectField("/contractorName", JsString(value))) shouldBe
            Left(ErrorWrapper(correlationId, ContractorNameFormatError.withPath("/contractorName")))
        }
      }
    }

    "return EmployerReferenceFormatError" when {
      Seq("ABC/12345", "123/ ABC", "123/ABCDEFGHIJK").foreach { value =>
        s"the employer reference is invalid: '$value'" in {
          validate(body = mtdRequestBodyJson.updateArrayOrObjectField("/employerRef", JsString(value))) shouldBe
            Left(ErrorWrapper(correlationId, EmployerReferenceFormatError.withPath("/employerRef")))
        }
      }
    }

    "return ValueFormatError" when {
      Seq("deductionAmount", "costOfMaterials", "grossAmountPaid").foreach { field =>
        Seq("-1", "1.234", "100000000000.00").foreach { value =>
          s"$field has an invalid value: $value" in {
            val path        = s"/periodData/0/$field"
            val invalidJson = mtdRequestBodyJson.updateArrayOrObjectField(path, JsNumber(BigDecimal(value)))

            validate(body = invalidJson) shouldBe Left(ErrorWrapper(correlationId, ValueFormatError.withPath(path)))
          }
        }
      }
    }

    "return DateFormatError" when {
      Seq("deductionFromDate", "deductionToDate").foreach { field =>
        Seq("2026", "2026-02-30", "2026-4-06").foreach { value =>
          s"$field has an invalid date: $value" in {
            val path        = s"/periodData/0/$field"
            val invalidJson = mtdRequestBodyJson.updateArrayOrObjectField(path, JsString(value))

            validate(body = invalidJson) shouldBe Left(
              ErrorWrapper(correlationId, DateFormatError.copy(message = "The provided date is invalid").withPath(path))
            )
          }
        }
      }
    }

    "return RuleUnalignedDeductionsPeriodError" when {
      Seq(("2025-04-06", "2025-05-05"), ("2027-04-06", "2027-05-05")).foreach { (from, to) =>
        s"the period $from to $to is outside the tax year" in {
          val period = periods.head ++ Json.obj("deductionFromDate" -> from, "deductionToDate" -> to)

          validate(body = withPeriods(Seq(period))) shouldBe
            Left(ErrorWrapper(correlationId, RuleUnalignedDeductionsPeriodError.withPath("/periodData/0")))
        }
      }
    }

    "return RuleDeductionsDateRangeInvalidError" when {
      Seq(("2026-04-07", "2026-05-06"), ("2026-06-06", "2026-05-05"), ("2026-04-06", "2026-06-05")).foreach { (from, to) =>
        s"the period $from to $to is not a single CIS month" in {
          val period = periods.head ++ Json.obj("deductionFromDate" -> from, "deductionToDate" -> to)

          validate(body = withPeriods(Seq(period))) shouldBe Left(
            ErrorWrapper(
              correlationId,
              RuleDeductionsDateRangeInvalidError.withPaths(Seq("/periodData/0/deductionFromDate", "/periodData/0/deductionToDate"))
            )
          )
        }
      }
    }

    "return RuleDuplicatePeriodError" when {
      "the same dates are supplied with different amounts" in {
        val invalidJson = withPeriods(Seq(periods.head, periods.head ++ Json.obj("deductionAmount" -> 380.99)))
        val error = RuleDuplicatePeriodError
          .copy(
            message = "More than one deduction period has been supplied or exists for the period '2026-04-06' to '2026-05-05'"
          )
          .withPaths(Seq("/periodData/0", "/periodData/1"))

        validate(body = invalidJson) shouldBe Left(ErrorWrapper(correlationId, error))
      }
    }

    "return RuleMissingDeductionOrGrossAmountError" when {
      "a period only contains a cost of materials" in {
        val invalidJson = withPeriods(Seq(periods.head - "deductionAmount" - "grossAmountPaid"))

        validate(body = invalidJson) shouldBe
          Left(ErrorWrapper(correlationId, RuleMissingDeductionOrGrossAmountError.withPath("/periodData/0")))
      }
    }

    "return multiple errors" when {
      "multiple amounts and dates have invalid formats" in {
        val invalidJson = mtdRequestBodyJson
          .updateArrayOrObjectField("/periodData/0/deductionAmount", JsNumber(-1))
          .updateArrayOrObjectField("/periodData/1/grossAmountPaid", JsNumber(BigDecimal("1.234")))
          .updateArrayOrObjectField("/periodData/0/deductionFromDate", JsString("2026"))

        validate(body = invalidJson) shouldBe Left(
          ErrorWrapper(
            correlationId,
            BadRequestError,
            Some(Seq(
              DateFormatError.copy(message = "The provided date is invalid").withPath("/periodData/0/deductionFromDate"),
              ValueFormatError.withPaths(Seq("/periodData/0/deductionAmount", "/periodData/1/grossAmountPaid"))
            ))
          )
        )
      }
    }
  }

}
